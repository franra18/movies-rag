package io.github.franra18.moviesrag.service;

import io.github.franra18.moviesrag.model.SearchPlan;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/** First LLM call: reads the request and decides what to search for. */
@Service
@Profile("!ingest")
public class SearchPlanner {

	private final ChatClient chatClient;
	private final Resource systemPrompt;

	public SearchPlanner(ChatClient.Builder chatClientBuilder,
			@Value("classpath:prompts/search-plan.st") Resource systemPrompt) {
		// Temperature 0: the same request gives the same query and filters, so eval runs are comparable
		this.chatClient = chatClientBuilder
				.defaultOptions(GoogleGenAiChatOptions.builder().temperature(0.0))
				.build();
		this.systemPrompt = systemPrompt;
	}

	public SearchPlan plan(String request) {
		SearchPlan plan = chatClient.prompt()
				.system(systemPrompt)
				.user(request)
				.call()
				.entity(SearchPlan.class);
		if (plan == null || plan.query() == null || plan.query().isBlank()) {
			// Better to search with the request as written than to fail it
			return new SearchPlan(request, null, null, null, null);
		}
		return plan;
	}
}
