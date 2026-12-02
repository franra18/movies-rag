# Examples

Real answers from the eval run of 2026-12-02 (`--recommend`): `gemini-3.5-flash-lite` for both calls, top-k 10. For each request: what the first call read from it, then the movies the second call picked and why. A ✓ marks a movie listed as expected in `eval/queries.json`.

## a sad movie to watch on a rainy day with my girlfriend

Searched for: A deeply emotional and melancholic drama focusing on heartbreak, loss, and poignant romance, perfect for a deeply moving viewing experience.

Language: English

> Here are some deeply emotional romantic dramas that you and your girlfriend can share together on a rainy day.

| # | Movie | Year | Why |
|---|---|---|---|
| 1 | Remember Me | 2010 | This romantic drama deals with tragic family events and grief, making it a fittingly sorrowful watch for a quiet afternoon with your girlfriend. |
| 2 | P.S. I Love You | 2007 | This emotional story of a young widow coping with the loss of her husband offers the heavy, tear-jerking atmosphere you want for a gloomy rainy day. |
| 3 | The Notebook ✓ | 2004 | This epic love story features themes of sadness and tears that will resonate deeply when you are cuddled up indoors with your partner. |
| 4 | Eternal Sunshine of the Spotless Mind ✓ | 2004 | This heartbreaking love story about relationship heartbreak and fading memories is a poignant choice to watch side-by-side on the couch. |
| 5 | Message in a Bottle | 1999 | This tale of love lost and a widowed shipbuilder dealing with tragic death provides the melancholic romance ideal for stormy weather. |

## a scary movie for a sleepover with friends, but not too gory

The negation turns into what is wanted. Before rewriting, the top search result was *Sleepover* (2004), a comedy that only shares a word with the request.

Searched for: A suspenseful and chilling horror movie focusing on psychological tension, jump scares, and spooky atmosphere rather than graphic violence and gore, perfect for a fun group viewing.

Language: English

> Here are some scary horror movies that are great for a sleepover with friends without being overly gory.

| # | Movie | Year | Why |
|---|---|---|---|
| 1 | Ouija | 2014 | This movie fits a sleepover with friends because a group of friends must confront their terrifying fears after awakening an ancient spirit board. |
| 2 | #Horror | 2015 | This film works well for a group of friends as it follows a group facing a night of horror sparked by an online social media game. |
| 3 | Paranormal Activity | 2007 | This spooky haunting film is great for watching late at night with friends when everyone is trying to sleep. |

## a 90s crime movie with sharp dialogue

The year range is read from the text and applied as a filter before ranking.

Searched for: A crime movie featuring sharp, witty dialogue, complex characters, and a gritty urban atmosphere.

Language: English

Filters: from 1990, to 1999

> Here are some 90s crime movies that feature sharp dialogue to match your request.

| # | Movie | Year | Why |
|---|---|---|---|
| 1 | Pulp Fiction ✓ | 1994 | This sprawling, comedic crime caper features a burger-loving hit man and his philosophical partner engaging in witty, memorable banter throughout their adventures. |
| 2 | Get Shorty | 1995 | Based on Elmore Leonard's novel, this comedy-thriller follows a Miami mobster navigating Hollywood with plenty of sharp, business-savvy talk. |
| 3 | Jackie Brown | 1997 | Also adapted from an Elmore Leonard work, this crime comedy delivers snappy exchanges among six players on the trail of a half a million in cash. |
| 4 | Out of Sight | 1998 | Hailed as a sly and vastly entertaining film, this romance-infused crime story features witty interplay between a smooth criminal and a federal marshal. |
| 5 | Reservoir Dogs ✓ | 1992 | This intense crime thriller includes a group of criminals in a warehouse trading fast-paced, edgy dialogue before their heist goes wrong. |

## two strangers wandering around a foreign city and slowly connecting

Out of 10 retrieved movies, only two fit, so only two come back.

Searched for: A romantic drama about two strangers who meet by chance in a foreign city and spend an evening wandering the streets together, sharing deep conversations and forming a profound emotional connection before dawn.

Language: English

> Here are the best movies from the catalogue that capture the magic of two strangers wandering a foreign city and slowly connecting.

| # | Movie | Year | Why |
|---|---|---|---|
| 1 | Before Sunrise ✓ | 1995 | This film perfectly captures your request as an American boy and a French girl spend a day and a night walking and talking together in Vienna. |
| 2 | Lost in Translation ✓ | 2003 | This movie fits your theme as two lost souls visiting Tokyo find solace and slowly connect away from their lives in America. |

## una película nostálgica sobre la amistad en la adolescencia

The search runs in English, the language of the overviews; the answer comes back in Spanish.

Searched for: A nostalgic coming-of-age drama exploring the bittersweet bond of teenage friendship, youthful innocence, and the poignant memories of growing up.

Language: Spanish

> Aquí tienes algunas recomendaciones nostálgicas sobre la amistad en la adolescencia.

| # | Movie | Year | Why |
|---|---|---|---|
| 1 | The Wood | 1999 | Captura perfectamente la nostalgia de la época mientras unos amigos recuerdan sus vivencias de crecimiento y niñez en Inglewood. |
| 2 | Stand by Me ✓ | 1986 | Esta película refleja la inocencia y los recuerdos imborrables de la amistad juvenil a través de un viaje de un grupo de chicos en la década de 1950. |

## Known weak spots

- Some reasons still read like a plot summary rather than a link to the request, mostly for fantasy, war and revenge requests.
- Runs aren't repeatable: the same request can get a slightly different rewritten query and different picks from one run to the next.
- The free tier allows 15 LLM requests per minute, about 7 recommendations.
