# Decisions

## License (2026-11-02)

MIT. Considered Apache 2.0 too, but MIT is simpler and enough for a personal project.

## Dataset (2026-11-02)

TMDB 5000 Movie Dataset from Kaggle, built from the TMDb API (license "Other", TMDb terms of use). The Movies Dataset (45k movies, 239 MB) has more titles but is much heavier and messier; 4,803 movies is enough to start and keeps embedding costs low.

No CSV is committed, neither raw nor cleaned: the data belongs to TMDb and `scripts/prepare_dataset.py` regenerates it in seconds.

## Data cleaning (2026-11-02)

Done once in Python (pandas) rather than in the Java ingestion. The raw CSV stores genres and keywords as JSON inside cells; flattening that in pandas takes a few lines, and the Java side only has to read a flat CSV.

- Text to embed: title, overview, tagline, genres, keywords.
- Metadata for filtering: year, runtime, vote_average, vote_count, original_language.
- Dropped: unreleased movies and overviews under 10 words (24 movies). Those overviews say nothing about the mood of the movie.
- No minimum vote count.
- `runtime = 0` is treated as missing.

## Framework (2026-11-03)

Spring Boot with Spring AI. I already work with Spring Boot, and Spring AI gives me the chat and embedding clients plus config through `application.yml`. LangChain4j and plain HTTP calls were the other options.

## Models (2026-11-03)

Both from the Gemini API, so there's a single API key.

- Embeddings: `gemini-embedding-2` at 768 dimensions. A quarter of the size of the default 3072, and this model normalizes truncated vectors itself. It replaces `task_type` with prefixes in the text, which I build myself:
  - movie: `title: {title} | text: {tagline, genres, keywords, overview}`
  - request: `task: search result | query: {request}`
- LLM: `gemini-2.5-flash-lite`. It only has to pick and explain a few movies from a short list, so the cheapest model should do. Changing it is one line of config.

Spring AI's Google GenAI embedding client sends a whole batch of texts in one `embedContent` call, and `gemini-embedding-2` answers that with a single aggregated vector instead of one per text. Movies are embedded one per request.

## Vector store (2026-11-03)

My own in-memory store: a list of movies with their vectors, cosine similarity against the request, top-k. With 4,779 vectors there's no need for a database yet.

Vectors are saved to `data/embeddings.csv` (`id` + vector) so they aren't requested again on every start. Separate from `movies.csv` because `prepare_dataset.py` rewrites that file, and because I can keep one embeddings file per text template to compare them. If the API rate limit cuts the ingestion halfway, it resumes from the ids already saved.

`SimpleVectorStore` was ruled out: it always computes the embeddings itself when adding documents, so it can't load precomputed ones, and it would batch them.

## One document per movie (2026-11-03)

No chunking. The longest text is under 200 words, far below the model's input limit.

## Gemini API free tier (2026-11-03)

Staying on the free tier. For `gemini-embedding-2` it allows 100 requests per minute, 30K tokens per minute and 1,000 requests per day. At one request per movie, the full ingestion takes about 5 days, so it has to wait between calls and resume from what's already in `embeddings.csv`. Requests made while testing count toward the same daily limit. While I tune the text template I'll work with a subset and only run the full ingestion at the end. Enabling billing would cost a few cents per full ingestion if waiting becomes a problem.

## Java and build (2026-11-05)

Java 25 with Maven. Spring AI 2.0 needs Spring Boot 4, which needs Java 17 or later, so any current LTS works; 25 is the newest one. Maven because most Spring AI examples use it.

## Package structure (2026-11-05)

By layer: `controller`, `service`, `repository`, `model`. It's the layout I already use at work. The vector store goes in `repository`, since it's where the movies and their vectors are kept.

## Model abstractions (2026-11-05)

Spring AI's `EmbeddingModel` and `ChatClient` are used directly, without interfaces of my own on top. Changing provider is already a config change. The prefixes and the one-movie-per-request rule live in the service that calls `EmbeddingModel`.

## API key (2026-11-05)

`application.yml` imports the `.env` file the Python scripts already use (`spring.config.import: optional:file:.env[.properties]`), so there's one place for the key. `optional:` keeps the app starting when the variable comes from the environment instead, as it will in CI or Docker.

## Running the ingestion (2026-11-09)

A Spring profile, `ingest`:

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=ingest
```

With it, an `ApplicationRunner` embeds the movies that aren't in `embeddings.csv` yet, appends them and the app exits. Without it, the app only reads the file and never calls the embedding API on startup.

Ingesting and serving requests are different jobs. On the free tier the full run takes about 5 days, so it's launched once a day until nothing is missing. Doing it in the background on every startup would spend the daily quota each time the app restarts, tests included. An endpoint would need a guard against two runs at the same time. Running it twice is safe: movies already in the file are skipped.

## CSV parsing (2026-11-09)

Apache Commons CSV. Some overviews and taglines contain commas and quotes, and three have line breaks inside the field, so splitting lines by commas doesn't work. Commons CSV deals with that and leaves the conversion to `Movie` to me: lists split by `|`, empty year and runtime. Jackson CSV and OpenCSV map rows to objects by themselves, but those same conversions would need extra configuration.

## embeddings.csv format (2026-11-09)

One line per movie, `id,vector`, with the 768 numbers separated by spaces in a single column. Each line is appended and flushed as soon as its vector arrives, so stopping the ingestion loses at most the line being written. When loading, a line without 768 numbers is skipped and that movie gets embedded again on the next run.

## Rate limits (2026-11-09)

No fixed pace: requests go out one after another and a 429 is handled when it comes. The per-minute limit is solved by waiting and retrying. The daily quota isn't, so the run stops there and the next one resumes. Both arrive as a 429; if the same movie still gets one after a few waits, it's treated as the daily quota.

## Ingestion timing (2026-11-09)

95 movies took 53 s, about 0.56 s each, with no 429 even though that pace is slightly above 100 requests per minute. At that speed the whole dataset would take about 45 minutes, so the free tier's 1,000 requests a day is what limits it, not the API: one run a day embeds about 1,000 movies in some 10 minutes, and the full ingestion takes 5 runs.

The full ingestion waits until the text template is chosen in phase 5. Changing the template afterwards would mean embedding every movie again.

## Retrieval (2026-11-14)

- **Top-k:** configurable in `movies-rag.search.top-k`, 5 by default. No similarity threshold: in the phase 2 experiment the scores of a good and a bad match were close, so a fixed cutoff would either drop good movies or keep everything. Deciding that nothing fits is left to the LLM in phase 6.
- **Query:** embedded as written, with the query prefix. Rewriting it with the LLM first is something to compare against this baseline, not the starting point.
- **Metadata filters:** the search takes optional filters (a range of years, a max runtime) and drops the movies that don't match before ranking. A year range rather than a decade, so "after 2000" fits as well as "the 90s". Pulling them out of free text is left for phase 6.
- **Vector only**, no keyword search. The test queries describe a mood, and their words rarely appear in the overviews. Revisit if failures come from names or titles.

## Text template (2026-11-18)

The phase 4 template stays. In the first evaluation most test queries got at least 3 reasonable movies in the top 5. The misses came from how the queries are written: they describe who the movie is for ("with my family on a Sunday afternoon"), use negations ("not too gory") or share a word with an unrelated title (*Sleepover*). A different template wouldn't fix those, so the full ingestion goes ahead with this one. Query rewriting, in phase 6, is the next thing to try.

## Generation (2026-12-02)

- **Two LLM calls per request.** The first reads the request and returns JSON: a rewritten query for the embedding search plus the year range and max runtime it mentions. Then comes the search, and the second call writes the recommendation. It doubles the quota spent per request, but regexes can't read "for young kids" or "not too gory", and those were the phase 5 misses.
- **Only the rewritten query is embedded.** Searching with both the original and the rewritten one would protect against a bad rewrite, at the cost of a second embedding call and merging two result lists. The eval profile compares it against the original query.
- **Context per movie:** title, year, runtime, genres, keywords, tagline, overview and vote average. Vote count and original language don't help explain why a movie fits.
- **Structured output.** The model returns an intro sentence and a list of `{movieId, reason}`, mapped to a record. The response is built from my own `Movie` data joined by id, so titles, years and poster URLs never come from the model.
- **Only retrieved movies.** The search returns 10 candidates; the model picks 3 to 5 of them, or none if nothing fits, and then says so. Ids that aren't among the candidates are dropped in code.
- **Reply in the language of the request.** The data is in English, but someone asking in Spanish gets a Spanish answer.
- **Temperature per call:** 0 for reading the request, so the same request always gives the same query and filters and eval runs stay comparable; 0.4 for writing, so the reasons don't all follow one mould. Max 1024 output tokens for both.

## Posters (2026-12-02)

TMDB 5000 has no poster column. `prepare_dataset.py` asks the TMDB API for each movie's `poster_path` once and stores it in `movies.csv`; the app builds `https://image.tmdb.org/t/p/w342{poster_path}` itself. The app never calls TMDB, so a request doesn't depend on a third service. Fetching posters at request time would avoid touching the dataset but add a network call that can fail on every recommendation. *The Movies Dataset* has a `poster_path` column, but it's a large download for one field and its paths date from 2017.

## LLM model change (2026-12-02)

`gemini-2.5-flash-lite` answers 404 to new API users: Google has closed it to them and points to `gemini-3.5-flash-lite`. Same role (the cheapest model that can pick and explain a few movies), so the switch is the one line in `application.yml`.

## Query rewriting stays (2026-12-02)

Against the same vectors, searching with the rewritten query found an expected movie for 8 of the 15 test requests (7 without it) and 12 expected movies (13 without it). The count barely moves, but the phase 5 misses are gone: *Sleepover* no longer shows up for a sleepover, the family request finds *Home Alone*, and the 90s crime request gets all three expected movies with filters read from the text. Two requests got worse (*inspiring true story*, *strangers in a foreign city*).

With the LLM picking from 10 candidates, 12 of 15 requests got an expected movie and none of the picks was made up.

## Response language (2026-12-02)

"Write in the language of the request" wasn't enough: most English requests got their answer in German. The first call now names the request's language in the search plan, at temperature 0, and the second is told to write in it. It costs a few tokens and no extra request. If the plan comes back empty, the answer is in English.

## LLM rate limit (2026-12-02)

The free tier allows `gemini-3.5-flash-lite` 15 requests per minute. A recommendation takes 2, so the app can serve about 7 a minute; the eval profile waits 9 s between requests that use the LLM.

## Fewer moving parts (2026-12-02)

The aim is a project that is easy to follow and still shows how RAG works, not perfect results.

- **One number for the search:** `top-k`, now 10, is also what the LLM chooses from. It replaces a separate candidates setting and a cap on picks; two settings for nearly the same thing made it unclear how many movies the model sees. 10 rather than 5 because choosing from 5 can only drop movies, while from 10 the model also brings up good ones the search ranked 6th to 10th (*Inception*, *The Others*, *Amélie* in the eval). No cap on picks: if more fit, the answer shows more. Search-only eval reports now count hits in the top 10, so they don't compare with the earlier top-5 ones.
- **No LLM call when the filters leave nothing.** The answer is a fixed English sentence and no movies; asking the model only to say that, in the right language, isn't worth a request out of 15 a minute.
- The poster URL stays in `Movie` for now. It moves to the API's response type in phase 7 only if that type needs it.

## Temperature 0 isn't repeatable (2026-12-02)

The generation entry above says temperature 0 makes the same request always give the same query. It doesn't: across three eval runs, "a sad movie to watch on a rainy day with my girlfriend" was rewritten three slightly different ways. Gemini doesn't guarantee identical output at temperature 0, so two eval runs differ a little even with no change in between: 11, 12 and 9 of 15 requests with an expected movie in runs that should have scored alike. A difference of one or two requests between runs says nothing; only bigger ones do. Temperature 0 stays, since it still keeps the plan close from run to run.

In `--recommend` the hit count also depends on how many movies the model picks: with no cap it may return all 10, which finds more expected movies than returning 3.
