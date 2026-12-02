package io.github.franra18.moviesrag.model;

import java.util.List;

/**
 * One row of data/movies.csv.
 *
 * @param year       null when the release date is unknown
 * @param tagline    empty when the movie has none
 * @param runtime    minutes; null when unknown (TMDB uses 0 for that)
 * @param posterPath TMDB image path such as "/abc.jpg"; empty when TMDB has no poster
 */
public record Movie(
		int id,
		String title,
		Integer year,
		String overview,
		String tagline,
		List<String> genres,
		List<String> keywords,
		Integer runtime,
		double voteAverage,
		int voteCount,
		String originalLanguage,
		String posterPath) {

	private static final String POSTER_BASE_URL = "https://image.tmdb.org/t/p/w342";

	public Movie {
		tagline = tagline == null ? "" : tagline;
		posterPath = posterPath == null ? "" : posterPath;
		genres = genres == null ? List.of() : List.copyOf(genres);
		keywords = keywords == null ? List.of() : List.copyOf(keywords);
		if (runtime != null && runtime <= 0) {
			runtime = null;
		}
	}

	/** Null when there is no poster. */
	public String posterUrl() {
		return posterPath.isEmpty() ? null : POSTER_BASE_URL + posterPath;
	}
}
