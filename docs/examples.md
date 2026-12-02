# Examples

Real answers from the eval run of 2026-12-02 (`--recommend`), with `gemini-3.5-flash-lite` for both calls and 10 candidates per request. For each request: what the first call read from it, then the movies the second call picked and why.

## a sad movie to watch on a rainy day with my girlfriend

- Searched for: *A deeply emotional and tragic drama centered on a poignant romance, exploring themes of heartbreak, loss, and enduring love.*
- Language: English

> Here are some emotional romance movies that you and your girlfriend can enjoy together on a rainy day.

| Movie | Why |
|---|---|
| The Notebook (2004) | This tearful and sad epic love story about an older man reading to a woman with Alzheimer's provides the ideal sentimental atmosphere to share with your girlfriend while staying indoors. |
| Titanic (1997) | You and your girlfriend can get lost together in this tragic tale of star-crossed lovers on a doomed ocean liner. |
| P.S. I Love You (2007) | This emotional drama about a young widow dealing with the loss of her husband offers a deeply moving romance to experience by your girlfriend's side. |
| Remember Me (2010) | This romantic drama brings together two people dealing with separate tragedies, making it a fittingly sorrowful watch for a gloomy afternoon with your partner. |

## a scary movie for a sleepover with friends, but not too gory

The negation turns into what is wanted. Before rewriting, the top result was *Sleepover* (2004), a comedy that only shares a word with the request.

- Searched for: *A suspenseful and chilling horror movie relying on creepy atmosphere, psychological tension, and jump scares rather than gore, perfect for a group viewing.*
- Language: English

> Here are some suspenseful and scary movies that rely on supernatural chills rather than excessive gore, making them great choices for a group of friends.

| Movie | Why |
|---|---|
| Ouija (2014) | This movie features a group of friends confronting terrifying supernatural forces, making it an ideal choice to watch together at a sleepover. |
| It Follows (2015) | Centered around a young adult and her teenage friends being relentlessly pursued by an inescapable entity, it delivers plenty of spooky group suspense. |
| #Horror (2015) | Following a group of young girls facing a night of insanity, this film captures the exact peer dynamic of a sleepover gone wrong. |
| The Conjuring (2013) | This paranormal investigation offers deeply terrifying atmosphere and scares focused on a family in a farmhouse rather than graphic violence. |
| Insidious (2010) | With its focus on dark spirits invading a family home, this suspenseful ghost story delivers heavy scares without relying on gore. |

## an animated movie for young kids, less than an hour and a half

The runtime limit is read from the text and applied as a filter before ranking.

- Searched for: *A delightful and gentle animated family movie tailored for young children, featuring colorful characters, simple and engaging stories, and wholesome themes in a bright, cheerful world.*
- Filters: up to 90 min
- Language: English

> Here are some delightful animated movies under an hour and a half that are perfect for young kids.

| Movie | Why |
|---|---|
| Winnie the Pooh (2011) | This 63-minute animated family feature follows Winnie the Pooh and his lovable friends on a gentle quest in the Hundred Acre Wood. |
| Pooh's Heffalump Movie (2005) | Running at 68 minutes, this family animation takes Winnie the Pooh and the rest of the pack on a charming and kid-friendly journey of discovery. |
| Bambi (1942) | At only 70 minutes long, this classic animated family film gently guides young viewers through the changing seasons of the forest as Bambi learns about life and friends. |
| The Tigger Movie (2000) | Clocking in at 77 minutes, this animated family movie features familiar characters like Pooh, Piglet, and Tigger in an exuberant adventure. |
| Chicken Little (2005) | At 81 minutes long, this animated comedy teams up a small-town chicken with a band of misfit friends to save the planet in a way that appeals to young audiences. |

## una película nostálgica sobre la amistad en la adolescencia

The search runs in English, the language of the overviews; the answer comes back in Spanish.

- Searched for: *A nostalgic coming-of-age drama exploring the deep bonds of teenage friendship, youthful innocence, and the bittersweet passage of time.*
- Language: Spanish

> Aquí tienes varias opciones nostálgicas que exploran los lazos de la amistad durante los años de juventud.

| Movie | Why |
|---|---|
| Stand by Me (1986) | Esta historia de un escritor que relata un viaje de su niñez captura perfectamente el tono nostálgico de la amistad y la pérdida de la inocencia en los años cincuenta. |
| The Perks of Being a Wallflower (2012) | Sigue a un adolescente ingenuo que encuentra refugio y amistad inolvidable junto a dos estudiantes mayores durante su etapa de instituto. |
| The Wood (1999) | El novio y sus dos mejores amigos recuerdan su crecimiento conjunto en los ochenta, capturando la nostalgia de las travesuras de la infancia. |

## Known weak spots

Some reasons still read like a plot summary, mostly for war and revenge requests (*Platoon*: "As a young recruit in Vietnam, Chris Taylor faces a moral crisis…"). The free tier allows 15 LLM requests per minute, about 7 recommendations.
