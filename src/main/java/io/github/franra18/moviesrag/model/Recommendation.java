package io.github.franra18.moviesrag.model;

import java.util.List;

/**
 * The answer to a request. Every movie comes from the catalogue; only the texts are written by
 * the LLM.
 *
 * @param intro  one sentence for the whole answer, in the language of the request
 * @param movies best first; empty when nothing in the catalogue fits
 */
public record Recommendation(String intro, List<RecommendedMovie> movies) {

	public Recommendation {
		movies = List.copyOf(movies);
	}

	/** @param reason why it fits this request */
	public record RecommendedMovie(Movie movie, String reason) {
	}
}
