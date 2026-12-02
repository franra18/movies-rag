package io.github.franra18.moviesrag.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.franra18.moviesrag.model.Movie;
import io.github.franra18.moviesrag.model.Recommendation;
import io.github.franra18.moviesrag.model.ScoredMovie;
import io.github.franra18.moviesrag.service.RecommendationService.Answer;
import io.github.franra18.moviesrag.service.RecommendationService.Pick;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecommendationServiceTest {

	private static ScoredMovie found(int id, String title) {
		return new ScoredMovie(new Movie(id, title, 2000, "Overview.", "", List.of("Drama"), List.of(), 100, 7.0, 10,
				"en", "/" + id + ".jpg"), 0.5);
	}

	private static List<Integer> ids(Recommendation recommendation) {
		return recommendation.movies().stream().map(movie -> movie.movie().id()).toList();
	}

	private final List<ScoredMovie> candidates = List.of(found(1, "One"), found(2, "Two"), found(3, "Three"));

	@Test
	void picksBecomeCatalogueMoviesWithTheirReasons() {
		Answer answer = new Answer("Two for tonight.", List.of(new Pick(2, "Quiet."), new Pick(1, "Sad.")));

		Recommendation recommendation = RecommendationService.keepCandidates(answer, candidates, 5);

		assertEquals("Two for tonight.", recommendation.intro());
		assertEquals(List.of(2, 1), ids(recommendation));
		assertEquals("Quiet.", recommendation.movies().getFirst().reason());
		assertEquals("https://image.tmdb.org/t/p/w342/2.jpg", recommendation.movies().getFirst().movie().posterUrl());
	}

	@Test
	void idsThatWerentCandidatesAreDropped() {
		Answer answer = new Answer("Intro.", List.of(new Pick(99, "Invented."), new Pick(3, "Real.")));

		assertEquals(List.of(3), ids(RecommendationService.keepCandidates(answer, candidates, 5)));
	}

	@Test
	void repeatsAreDroppedAndPicksCapped() {
		Answer answer = new Answer("Intro.",
				List.of(new Pick(1, "a"), new Pick(1, "again"), new Pick(2, "b"), new Pick(3, "c")));

		assertEquals(List.of(1, 2), ids(RecommendationService.keepCandidates(answer, candidates, 2)));
	}

	@Test
	void noPicksIsAValidAnswer() {
		Answer answer = new Answer("Nothing in the catalogue fits.", null);

		assertTrue(RecommendationService.keepCandidates(answer, candidates, 5).movies().isEmpty());
	}

	@Test
	void describeGivesTheModelWhatItNeedsToExplainAPick() {
		Movie movie = new Movie(5, "Four Rooms", 1995, "A bellhop's first night.", "Twelve guests.",
				List.of("Crime", "Comedy"), List.of("hotel", "bet"), 98, 6.5, 530, "en", "");

		assertEquals("""
				id: 5
				Four Rooms (1995) | 98 min | Crime, Comedy | rated 6.5/10
				Tagline: Twelve guests.
				Keywords: hotel, bet
				Overview: A bellhop's first night.""",
				RecommendationService.describe(List.of(new ScoredMovie(movie, 0.8))));
	}
}
