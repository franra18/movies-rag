package io.github.franra18.moviesrag.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SearchPlanTest {

	@Test
	void filtersCarryTheYearsAndRuntime() {
		SearchPlan plan = new SearchPlan("crime", "English", 1990, 1999, 120);

		assertEquals(new SearchFilters(1990, 1999, 120), plan.filters());
	}

	@Test
	void zeroMeansNotMentioned() {
		SearchPlan plan = new SearchPlan("crime", "English", 0, 0, 0);

		assertEquals(SearchFilters.NONE, plan.filters());
	}

	@Test
	void invertedYearRangeIsIgnoredButRuntimeKept() {
		SearchPlan plan = new SearchPlan("crime", "English", 2000, 1990, 90);

		assertEquals(new SearchFilters(null, null, 90), plan.filters());
	}

	@Test
	void languageDefaultsToEnglish() {
		assertEquals("English", new SearchPlan("crime", " ", null, null, null).language());
	}
}
