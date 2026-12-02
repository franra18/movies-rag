package io.github.franra18.moviesrag.model;

/**
 * What the LLM reads in a request: the text to embed, the language to answer in and the filters
 * it mentions. A null filter means the request doesn't mention it.
 *
 * @param query      the request rewritten as the kind of text found in an overview
 * @param language   the request's language by its English name, such as "Spanish"
 * @param maxRuntime minutes
 */
public record SearchPlan(String query, String language, Integer fromYear, Integer toYear, Integer maxRuntime) {

	public SearchPlan {
		language = language == null || language.isBlank() ? "English" : language;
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
