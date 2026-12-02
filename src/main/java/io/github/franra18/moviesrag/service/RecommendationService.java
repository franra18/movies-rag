package io.github.franra18.moviesrag.service;

import io.github.franra18.moviesrag.MoviesRagProperties;
import io.github.franra18.moviesrag.model.Movie;
import io.github.franra18.moviesrag.model.Recommendation;
import io.github.franra18.moviesrag.model.Recommendation.RecommendedMovie;
import io.github.franra18.moviesrag.model.ScoredMovie;
import io.github.franra18.moviesrag.model.SearchPlan;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/** The whole query path: plan the search, retrieve candidates, let the LLM pick and explain. */
@Service
@Profile("!ingest")
public class RecommendationService {

	private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

	/** What the LLM is asked to return. Ids only: the movie data comes from the catalogue. */
	record Answer(String intro, List<Pick> picks) {
	}

	record Pick(int movieId, String reason) {
	}

	private final SearchPlanner planner;
	private final SearchService searchService;
	private final ChatClient chatClient;
	private final Resource systemPrompt;
	private final Resource userPrompt;
	private final int candidates;
	private final int maxPicks;

	public RecommendationService(SearchPlanner planner, SearchService searchService,
			ChatClient.Builder chatClientBuilder, MoviesRagProperties properties,
			@Value("classpath:prompts/recommend-system.st") Resource systemPrompt,
			@Value("classpath:prompts/recommend-user.st") Resource userPrompt) {
		this.planner = planner;
		this.searchService = searchService;
		this.chatClient = chatClientBuilder.build();
		this.systemPrompt = systemPrompt;
		this.userPrompt = userPrompt;
		this.candidates = properties.recommend().candidates();
		this.maxPicks = properties.recommend().maxPicks();
	}

	public Recommendation recommend(String request) {
		if (request == null || request.isBlank()) {
			throw new IllegalArgumentException("Empty request");
		}
		return recommend(request, planner.plan(request));
	}

	/** With a plan made beforehand, so the eval can report it without asking the LLM twice. */
	public Recommendation recommend(String request, SearchPlan plan) {
		log.info("Search plan for \"{}\": {}", request, plan);
		List<ScoredMovie> found = searchService.search(plan.query(), plan.filters(), candidates);

		Answer answer = chatClient.prompt()
				.system(s -> s.text(systemPrompt)
						.param("maxPicks", maxPicks)
						.param("language", plan.language()))
				.user(u -> u.text(userPrompt)
						.param("request", request)
						.param("candidates", describe(found)))
				.call()
				.entity(Answer.class);
		return keepCandidates(answer, found, maxPicks);
	}

	/**
	 * The guard against invented movies: picks whose id wasn't among the candidates are dropped,
	 * as are repeats and anything past maxPicks.
	 */
	static Recommendation keepCandidates(Answer answer, List<ScoredMovie> found, int maxPicks) {
		if (answer == null) {
			throw new IllegalStateException("The model returned no answer");
		}
		Map<Integer, Movie> byId = found.stream()
				.map(ScoredMovie::movie)
				.collect(Collectors.toMap(Movie::id, Function.identity()));
		List<RecommendedMovie> movies = new ArrayList<>();
		Set<Integer> seen = new HashSet<>();
		for (Pick pick : answer.picks() == null ? List.<Pick>of() : answer.picks()) {
			Movie movie = byId.get(pick.movieId());
			if (movie == null) {
				log.warn("Dropping movie {}: it wasn't among the candidates", pick.movieId());
			} else if (seen.add(movie.id()) && movies.size() < maxPicks) {
				movies.add(new RecommendedMovie(movie, pick.reason()));
			}
		}
		return new Recommendation(answer.intro(), movies);
	}

	/** The candidates as the LLM reads them, one block per movie. */
	static String describe(List<ScoredMovie> found) {
		if (found.isEmpty()) {
			return "(none: no movie in the catalogue matches the filters)";
		}
		return found.stream().map(ScoredMovie::movie).map(RecommendationService::describe)
				.collect(Collectors.joining("\n\n"));
	}

	private static String describe(Movie movie) {
		StringBuilder out = new StringBuilder("id: ").append(movie.id()).append('\n')
				.append(movie.title());
		if (movie.year() != null) {
			out.append(" (").append(movie.year()).append(')');
		}
		List<String> details = new ArrayList<>();
		if (movie.runtime() != null) {
			details.add(movie.runtime() + " min");
		}
		if (!movie.genres().isEmpty()) {
			details.add(String.join(", ", movie.genres()));
		}
		details.add(String.format(Locale.ROOT, "rated %.1f/10", movie.voteAverage()));
		out.append(" | ").append(String.join(" | ", details)).append('\n');
		if (!movie.tagline().isEmpty()) {
			out.append("Tagline: ").append(movie.tagline()).append('\n');
		}
		if (!movie.keywords().isEmpty()) {
			out.append("Keywords: ").append(String.join(", ", movie.keywords())).append('\n');
		}
		return out.append("Overview: ").append(movie.overview()).toString();
	}
}
