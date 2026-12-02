package io.github.franra18.moviesrag.model;

/**
 * What the LLM reads in a request: the text to embed and the filters it mentions. Null means the
 * request doesn't mention it.
 *
 * @param query      the request rewritten as the kind of text found in an overview
 * @param maxRuntime minutes
 */
public record SearchPlan(String query, Integer fromYear, Integer toYear, Integer maxRuntime) {

	public SearchPlan {
		// The JSON schema asks for every field, so a model can send 0 where it means "not mentioned"
		fromYear = positiveOrNull(fromYear);
		toYear = positiveOrNull(toYear);
		maxRuntime = positiveOrNull(maxRuntime);
	}

	/** A year range that ends before it starts is ignored rather than failing the request. */
	public SearchFilters filters() {
		boolean validRange = fromYear == null || toYear == null || fromYear <= toYear;
		return new SearchFilters(validRange ? fromYear : null, validRange ? toYear : null, maxRuntime);
	}

	private static Integer positiveOrNull(Integer value) {
		return value == null || value <= 0 ? null : value;
	}
}
