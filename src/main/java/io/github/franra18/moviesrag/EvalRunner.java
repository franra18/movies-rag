package io.github.franra18.moviesrag;

import io.github.franra18.moviesrag.model.Movie;
import io.github.franra18.moviesrag.model.Recommendation;
import io.github.franra18.moviesrag.model.ScoredMovie;
import io.github.franra18.moviesrag.model.SearchFilters;
import io.github.franra18.moviesrag.model.SearchPlan;
import io.github.franra18.moviesrag.repository.MovieVectorStore;
import io.github.franra18.moviesrag.service.RecommendationService;
import io.github.franra18.moviesrag.service.SearchPlanner;
import io.github.franra18.moviesrag.service.SearchService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the queries in eval/queries.json and writes a Markdown report to eval/results/, to compare
 * one version of the search with another. Started with the "eval" profile. Options:
 * <ul>
 * <li>--rewrite: search with the query and filters the LLM reads from each request, instead of the
 * request as written and the filters in the file
 * <li>--recommend: the whole query path, reporting the movies the LLM picks and why
 * <li>--label=name: added to the file name
 * </ul>
 */
@Component
@Profile("eval")
class EvalRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(EvalRunner.class);
	private static final Path QUERIES = Path.of("eval/queries.json");
	private static final Path RESULTS = Path.of("eval/results");

	record EvalQuery(String query, List<String> expected, SearchFilters filters) {
	}

	/** One query's outcome: the titles it returned and its section of the report. */
	private record Outcome(Set<String> titles, String section) {
	}

	private final SearchService searchService;
	private final SearchPlanner planner;
	private final RecommendationService recommendationService;
	private final MovieVectorStore vectorStore;
	private final JsonMapper jsonMapper;
	private final int topK;
	private final Duration llmPause;

	EvalRunner(SearchService searchService, SearchPlanner planner, RecommendationService recommendationService,
			MovieVectorStore vectorStore, JsonMapper jsonMapper, MoviesRagProperties properties,
			@Value("${eval.llm-pause}") Duration llmPause) {
		this.searchService = searchService;
		this.planner = planner;
		this.recommendationService = recommendationService;
		this.vectorStore = vectorStore;
		this.jsonMapper = jsonMapper;
		this.topK = properties.search().topK();
		this.llmPause = llmPause;
	}

	@Override
	public void run(ApplicationArguments args) throws IOException, InterruptedException {
		boolean recommend = args.containsOption("recommend");
		boolean rewrite = recommend || args.containsOption("rewrite");
		List<EvalQuery> queries = jsonMapper.readValue(Files.readString(QUERIES, StandardCharsets.UTF_8),
				new TypeReference<List<EvalQuery>>() {
				});
		// An expected movie without a vector can't be found yet, so it isn't counted as a miss
		Set<String> withVector = vectorStore.entries().stream()
				.map(entry -> entry.movie().title())
				.collect(Collectors.toSet());

		StringBuilder sections = new StringBuilder();
		int queriesWithAHit = 0;
		int found = 0;
		int findable = 0;
		for (EvalQuery query : queries) {
			if (rewrite && sections.length() > 0) {
				Thread.sleep(llmPause);
			}
			SearchPlan plan = rewrite ? planner.plan(query.query()) : null;
			Outcome outcome = recommend ? recommendation(query, plan) : search(query, plan);

			List<String> canBeFound = query.expected().stream().filter(withVector::contains).toList();
			List<String> noVector = query.expected().stream().filter(title -> !withVector.contains(title)).toList();
			int hits = (int) canBeFound.stream().filter(outcome.titles()::contains).count();
			if (hits > 0) {
				queriesWithAHit++;
			}
			found += hits;
			findable += canBeFound.size();

			sections.append("\n## ").append(query.query()).append("\n\n");
			if (plan != null) {
				sections.append("Searched for: ").append(plan.query()).append("\n\n")
						.append("Language: ").append(plan.language()).append("\n\n");
			}
			String filters = describe(plan != null ? plan.filters() : filtersOf(query));
			if (!filters.isEmpty()) {
				sections.append("Filters: ").append(filters).append("\n\n");
			}
			sections.append("Expected found: ").append(hits).append(" of ").append(canBeFound.size());
			if (!noVector.isEmpty()) {
				sections.append(" (no vector yet: ").append(String.join(", ", noVector)).append(")");
			}
			sections.append("\n\n").append(outcome.section());
		}

		String mode = recommend ? "recommendations" : rewrite ? "search, rewritten queries" : "search";
		String label = args.containsOption("label") ? args.getOptionValues("label").getFirst() : "";
		LocalDateTime now = LocalDateTime.now();
		String report = "# Eval of " + mode + ", " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
				+ (label.isEmpty() ? "" : " (" + label + ")") + "\n\n"
				+ "- " + vectorStore.size() + " movies with a vector" + (recommend ? "" : ", top-k " + topK) + "\n"
				+ "- Queries with at least one expected movie in the results: " + queriesWithAHit + " of " + queries.size() + "\n"
				+ "- Expected movies found: " + found + " of " + findable + " that have a vector\n"
				+ sections;

		Files.createDirectories(RESULTS);
		String fileName = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))
				+ (label.isEmpty() ? "" : "-" + label) + ".md";
		Path file = RESULTS.resolve(fileName);
		Files.writeString(file, report, StandardCharsets.UTF_8);
		log.info("{} of {} queries found an expected movie, report in {}", queriesWithAHit, queries.size(), file);
	}

	private Outcome search(EvalQuery query, SearchPlan plan) {
		List<ScoredMovie> results = plan == null
				? searchService.search(query.query(), filtersOf(query))
				: searchService.search(plan.query(), plan.filters());
		StringBuilder table = new StringBuilder("| # | Movie | Year | Score |\n|---|---|---|---|\n");
		for (int i = 0; i < results.size(); i++) {
			ScoredMovie result = results.get(i);
			table.append("| ").append(i + 1)
					.append(" | ").append(title(result.movie(), query))
					.append(" | ").append(year(result.movie()))
					.append(" | ").append(String.format(Locale.ROOT, "%.3f", result.score()))
					.append(" |\n");
		}
		return new Outcome(titles(results.stream().map(ScoredMovie::movie).toList()), table.toString());
	}

	private Outcome recommendation(EvalQuery query, SearchPlan plan) {
		Recommendation recommendation = recommendationService.recommend(query.query(), plan);
		StringBuilder out = new StringBuilder("> ").append(recommendation.intro()).append("\n\n");
		if (!recommendation.movies().isEmpty()) {
			out.append("| # | Movie | Year | Why |\n|---|---|---|---|\n");
			for (int i = 0; i < recommendation.movies().size(); i++) {
				Recommendation.RecommendedMovie pick = recommendation.movies().get(i);
				out.append("| ").append(i + 1)
						.append(" | ").append(title(pick.movie(), query))
						.append(" | ").append(year(pick.movie()))
						.append(" | ").append(pick.reason().replace("|", "\\|"))
						.append(" |\n");
			}
		}
		return new Outcome(titles(recommendation.movies().stream().map(Recommendation.RecommendedMovie::movie).toList()),
				out.toString());
	}

	private static SearchFilters filtersOf(EvalQuery query) {
		return query.filters() == null ? SearchFilters.NONE : query.filters();
	}

	private static Set<String> titles(List<Movie> movies) {
		return movies.stream().map(Movie::title).collect(Collectors.toSet());
	}

	private static String title(Movie movie, EvalQuery query) {
		return movie.title() + (query.expected().contains(movie.title()) ? " ✓" : "");
	}

	private static String year(Movie movie) {
		return movie.year() == null ? "" : movie.year().toString();
	}

	private static String describe(SearchFilters filters) {
		List<String> applied = new ArrayList<>();
		if (filters.fromYear() != null) {
			applied.add("from " + filters.fromYear());
		}
		if (filters.toYear() != null) {
			applied.add("to " + filters.toYear());
		}
		if (filters.maxRuntime() != null) {
			applied.add("up to " + filters.maxRuntime() + " min");
		}
		return String.join(", ", applied);
	}
}
