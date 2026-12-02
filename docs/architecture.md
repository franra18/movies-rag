# Architecture

```mermaid
flowchart TB
    subgraph ingestion["Ingestion (once, resumable)"]
        csv["movies.csv"] --> text["Text per movie<br/>title: … | text: …"]
        text --> embedDoc["gemini-embedding-2<br/>768 dims, one movie per request"]
        embedDoc --> vectors[("embeddings.csv<br/>id + vector")]
    end

    subgraph query["Query (every request)"]
        request["User request"] --> plan["gemini-3.5-flash-lite<br/>rewritten query, filters, language"]
        plan --> embedQuery["gemini-embedding-2<br/>task: search result | query: …"]
        embedQuery --> store["In-memory store<br/>filters, cosine similarity, top 10"]
        store --> llm["gemini-3.5-flash-lite<br/>picks and explains, by movie id"]
        llm --> answer["Recommendations<br/>movie data joined by id"]
    end

    vectors -- "loaded at startup" --> store
    csv -- "movie data" --> store
```

The app has two paths that only meet in the vector store: ingestion fills it, queries read from it.

## Ingestion

Runs once, not on every request. For each movie in `movies.csv` it builds a text from the title, tagline, genres, keywords and overview, and sends it to `gemini-embedding-2`, which returns a vector of 768 numbers. Movies with a similar mood end up with vectors pointing in similar directions.

The vectors are saved to `data/embeddings.csv` next to the movie id. Embedding is the slow, rate-limited part (one request per movie, 1,000 requests a day on the free tier), so it can stop and resume where it left off, and the app only loads the file on startup.

## Query

For each request there are two LLM calls with a search in between:

1. **Plan.** `gemini-3.5-flash-lite` reads the request and returns JSON: the request rewritten as the kind of text an overview would contain, the year range and max runtime it mentions, and the language it's written in. "A scary movie for a sleepover, not too gory" becomes a description of an atmospheric horror movie, because a request says who it's for and an overview says what happens.
2. **Retrieve.** The rewritten query is embedded with the same model as the movies. It has to be the same one: vectors from different models live in different spaces and can't be compared. The in-memory store drops the movies that fail the filters, compares the vector with the rest using cosine similarity and keeps the top 10.
3. **Generate.** The request and those 10 movies go into a second prompt. The model picks the ones that fit, as many as fit or none, and writes one sentence for each on why, in the language of the request.

If the filters leave no movie, the second call is skipped.

## Prefixes

A request and a movie are different kinds of text. The request says what you want ("something sad for a rainy day"); the overview says what happens in the movie. `gemini-embedding-2` takes a prefix that tells it which one it's looking at:

- movie: `title: {title} | text: {tagline, genres, keywords, overview}`
- request: `task: search result | query: {request}`

All movies and all requests must use the same format, otherwise the vectors stop being comparable.

## Why the LLM shouldn't make up movies

It only gets the 10 retrieved movies and is told to choose from them, so its answer is grounded in the dataset instead of whatever it remembers. That reduces made-up movies but doesn't rule them out. So the model returns movie ids, not titles: each id is checked against the retrieved list, and the title, year and poster in the answer come from the catalogue, never from the model.

## First numbers

`scripts/embedding_experiment.py` embeds one request, "a sad movie to watch on a rainy day with my girlfriend", and three movies:

| Movie | With prefixes | Without prefixes |
|---|---|---|
| The Notebook | 0.6847 | 0.6955 |
| Blue Valentine | 0.6659 | 0.6785 |
| Crank | 0.5923 | 0.6066 |

The order is right, but the scores are close together: an unrelated action movie still gets 0.59, since everything is English text about movies. The ranking is what matters, not the absolute value, which makes a fixed similarity threshold risky. With a single request the prefixes barely change anything; they'll be compared on the evaluation queries.
