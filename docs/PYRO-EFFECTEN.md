# Pyro Engine: alle effecten

Dit bestand wordt gemaakt uit de code (`EffectDocs`) en in de tests vergeleken; pas het niet met de hand aan.

**Status.** "Technisch getest" betekent: het effect start, eindigt, blijft binnen zijn grenzen en verschilt van alle andere
(unit-tests), en de vorm is bekeken in een tekening van de berekende stippen. Niemand heeft het nog in een echte Minecraft-client
beoordeeld. Dat doe jij: `/pyro rate <effect> visueel_beoordeeld` of `goedgekeurd`; dat oordeel staat in `plugins/PyroEngine/results.yml`.

**Volgende stap voor elk effect:** in de testarena bekijken, vergelijken met een video van het echte effect en zo nodig de standaardwaarden bijstellen.

## Klassieke boeketten

### Peony (`peony`)

- **Echt:** De bekendste bol: sterren vliegen gelijk alle kanten op en laten geen spoor achter.
- **Techniek (shell):** Sterren gelijkmatig over een bol (Fibonacci-rooster), alleen de gloeiende koppen.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=90` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=red`, `detail=-`, `break=-`, `volume=1` (0..2)

### Chrysanthemum (`chrysanthemum`)

- **Echt:** Een bol zoals de peony, maar elke ster trekt een zichtbaar spoor van vonken.
- **Techniek (shell):** Zelfde gelijkmatige bol, minder sterren, met een spoor dat 14 ticks nagloeit.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=64` (1..400), `life=34` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=14` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold>red`, `detail=-`, `break=-`, `volume=1` (0..2)

### Dahlia (`dahlia`)

- **Echt:** Een peony met weinig, maar grote en langer brandende sterren.
- **Techniek (shell):** Een kwart van de sterren van een peony; elke ster bestaat uit vier stippen en vliegt verder.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=11` (1..30), `stars=26` (1..400), `life=46` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=magenta`, `detail=-`, `break=-`, `volume=1` (0..2)

### Pistil (`pistil`)

- **Echt:** Een bol met een tweede, kleinere bol in een andere kleur als hart.
- **Techniek (shell):** Buitenbol in de eerste kleur, binnenbol op 40% van de straal in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=100` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=blue,yellow`, `detail=-`, `break=-`, `volume=1` (0..2), `core=0.4` (0.1..0.9)

### Diadem (`diadem`)

- **Echt:** Een bol met in het midden een groepje sterren dat stil blijft hangen, vaak in een andere kleur.
- **Techniek (shell):** Buitenbol met korte sporen; in het hart stilstaande, knipperende sterren die langer branden.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=72` (1..400), `life=38` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=6` (0..80), `tail-spacing=0.55` (0.1..4), `colors=purple,silver`, `detail=-`, `break=-`, `volume=1` (0..2)

### Spider (`spider`)

- **Echt:** Een harde, snelle klap: weinig sterren schieten in rechte, vlakke lijnen weg, als de poten van een spin.
- **Techniek (shell):** Weinig sterren met hoge beginsnelheid en veel luchtweerstand; bijna geen zwaartekracht, dichte rechte sporen.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=13` (1..30), `stars=26` (1..400), `life=24` (4..300), `gravity=0.002` (-0.05..0.2), `drag=0.82` (0.5..0.999), `trail=18` (0..80), `tail-spacing=0.3` (0.1..4), `colors=gold`, `detail=-`, `break=-`, `volume=1` (0..2)

### Crown (`crown`)

- **Echt:** Een grote gouden bol waarvan de lange sporen omkrullen en zo een kroon vormen; de punten eindigen in kleur.
- **Techniek (shell):** Alleen de bovenste twee derde van de bol; lange sporen, en in het laatste kwart krijgen de koppen de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=11` (1..30), `stars=48` (1..400), `life=64` (4..300), `gravity=0.016` (-0.05..0.2), `drag=0.93` (0.5..0.999), `trail=24` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold,red`, `detail=-`, `break=-`, `volume=1` (0..2)

### Half-and-half / Split (`half`)

- **Echt:** Een bol die precies in tweeën is gedeeld: de ene helft heeft een andere kleur dan de andere.
- **Techniek (shell):** De bol wordt gedeeld door een vlak dat schuin naar het publiek staat; elke kant een kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=96` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=red,blue`, `detail=-`, `break=-`, `volume=1` (0..2), `tilt=25` (-90..90)

### Color-changing / Ghost (`ghost`)

- **Echt:** De sterren veranderen tijdens het vliegen van kleur; bij een ghost gaan ze tussendoor uit, als een golf door de bol.
- **Techniek (shell):** Kleurverloop met een donker stuk; het moment verschuift met de plaats in de bol, dus de wisseling loopt van links naar rechts.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=100` (1..400), `life=54` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=red>red>dark>blue>dark>green`, `detail=-`, `break=-`, `volume=1` (0..2), `wave=0.35` (0..0.8)

## Hangend en vallend

### Willow (`willow`)

- **Echt:** Zachte bol waarvan de sterren heel lang branden en in lange, dunne slierten naar beneden hangen als een treurwilg.
- **Techniek (shell):** Weinig sterren, zachte klap, lange levensduur; het spoor gloeit 45 ticks na en zakt mee.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=34` (1..400), `life=96` (4..300), `gravity=0.013` (-0.05..0.2), `drag=0.93` (0.5..0.999), `trail=45` (0..80), `tail-spacing=0.45` (0.1..4), `colors=gold>charcoal`, `detail=-`, `break=-`, `volume=1` (0..2)

### Kamuro (`kamuro`)

- **Echt:** Japanse 'jongenskapsel'-bom: een heel dichte bol goud- of zilverglitter die lang blijft staan en langzaam uitzakt.
- **Techniek (shell):** Veel sterren op een volle bol, fonkelend spoor dat lang blijft; de vorm blijft rond tot het eind.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=12` (1..30), `stars=84` (1..400), `life=72` (4..300), `gravity=0.009` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=34` (0..80), `tail-spacing=0.7` (0.1..4), `colors=kamuro`, `detail=-`, `break=-`, `volume=1` (0..2)

### Brocade (`brocade`)

- **Echt:** Een bol met grove, wijd uitwaaierende sporen van helder goud, voller en ruwer dan een chrysanthemum.
- **Techniek (shell):** Sporen met veel spreiding (0,16 blok) en losse witte vonken, middellange brandduur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=11` (1..30), `stars=56` (1..400), `life=52` (4..300), `gravity=0.014` (-0.05..0.2), `drag=0.91` (0.5..0.999), `trail=24` (0..80), `tail-spacing=0.4` (0.1..4), `colors=brocade`, `detail=-`, `break=-`, `volume=1` (0..2)

### Brocade Crown (`brocade-crown`)

- **Echt:** Een brocade die groter opent en lang doorhangt, zodat er een gouden koepel ontstaat, vaak met gekleurde punten.
- **Techniek (shell):** Brocade-sporen op alleen de bovenste helft, langere brandduur; aan het eind strobe-punten in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=14` (1..30), `stars=52` (1..400), `life=84` (4..300), `gravity=0.015` (-0.05..0.2), `drag=0.93` (0.5..0.999), `trail=32` (0..80), `tail-spacing=0.55` (0.1..4), `colors=brocade,white`, `detail=-`, `break=-`, `volume=1` (0..2)

### Palm (`palm`)

- **Echt:** Een dikke stam omhoog en dan een paar grote, dikke takken die omkrullen als palmbladeren.
- **Techniek (shell):** 8 dikke sterren in een kring schuin omhoog, met zware sporen; onder het hart een stam van vonken.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=11` (1..30), `stars=8` (1..400), `life=58` (4..300), `gravity=0.02` (-0.05..0.2), `drag=0.93` (0.5..0.999), `trail=30` (0..80), `tail-spacing=0.16` (0.1..4), `colors=gold`, `detail=-`, `break=-`, `volume=1` (0..2)

### Coconut (`coconut`)

- **Echt:** Een palm met nog minder en nog dikkere takken, die aan het eind elk in een klein boeketje openspringen.
- **Techniek (shell):** 5 heel dikke takken; aan het eind van elke tak een kleine tweede explosie met gekraak.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=12` (1..30), `stars=5` (1..400), `life=44` (4..300), `gravity=0.018` (-0.05..0.2), `drag=0.93` (0.5..0.999), `trail=26` (0..80), `tail-spacing=0.12` (0.1..4), `colors=silver,green`, `detail=-`, `break=-`, `volume=1` (0..2)

### Horsetail (`horsetail`)

- **Echt:** Zware sterren die nauwelijks openspatten en meteen als een paardenstaart naar beneden vallen.
- **Techniek (shell):** Smalle, korte sprong omhoog en dan bijna recht vallende sterren met lange sporen.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=4` (1..30), `stars=40` (1..400), `life=80` (4..300), `gravity=0.026` (-0.05..0.2), `drag=0.95` (0.5..0.999), `trail=34` (0..80), `tail-spacing=0.5` (0.1..4), `colors=gold>charcoal`, `detail=-`, `break=-`, `volume=1` (0..2)

### Waterfall (`waterfall`)

- **Echt:** Een gordijn van zilveren of gouden vonken dat van een rechte lijn naar beneden stroomt (Niagara).
- **Techniek (shell):** Een rij van twee keer 'size' breed op 'height' hoogte laat een tijd lang doorlopend vonken vallen; geen explosie.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** sissen.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=11` (1..30), `stars=26` (1..400), `life=46` (4..300), `gravity=0.02` (-0.05..0.2), `drag=0.97` (0.5..0.999), `trail=12` (0..80), `tail-spacing=0.7` (0.1..4), `colors=silver>white>charcoal`, `detail=-`, `break=-`, `volume=1` (0..2), `duration=110` (5..1200)

### Falling Leaves (`falling-leaves`)

- **Echt:** Sterren die langzaam naar beneden dwarrelen, heen en weer zwevend als herfstbladeren.
- **Techniek (beweging):** Lage eindsnelheid; elke ster zwaait op zijn eigen maat heen en weer en gloeit daarbij op en neer.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=8` (1..30), `stars=44` (1..400), `life=130` (4..300), `gravity=0.011` (-0.05..0.2), `drag=0.88` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=autumn`, `detail=-`, `break=-`, `volume=1` (0..2)

### Time Rain (`time-rain`)

- **Echt:** Sterren met een langzaam brandend, sissend spoor: na de klap regent het met vertraging fonkelende vonken.
- **Techniek (shell):** Langzaam vallende sterren strooien vonken die pas na 10 tot 30 ticks opflitsen, met gesis.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal, daarna sissen.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=10` (1..30), `stars=40` (1..400), `life=80` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=10` (0..80), `tail-spacing=1.1` (0.1..4), `colors=gold>charcoal`, `detail=-`, `break=-`, `volume=1` (0..2)

### Weeping / Drizzle (`drizzle`)

- **Echt:** Fijne druppels die na elkaar loslaten en in dunne lijntjes naar beneden 'huilen'.
- **Techniek (shell):** Uit een kleine wolk laten sterren een voor een los; ze vallen recht met een dun, kort spoor.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=6` (1..30), `stars=60` (1..400), `life=60` (4..300), `gravity=0.014` (-0.05..0.2), `drag=0.97` (0.5..0.999), `trail=9` (0..80), `tail-spacing=0.5` (0.1..4), `colors=cyan>blue`, `detail=-`, `break=-`, `volume=1` (0..2)

## Beweging en splitsing

### Crossette (`crossette`)

- **Echt:** Elke ster breekt onderweg met een tikje in vier stukken, die een kruis vormen.
- **Techniek (beweging):** Op 'split' van de brandduur vervangt elke ster zichzelf door vier sterren haaks op zijn vliegrichting.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en een tik per splitsing.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=16` (1..400), `life=34` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=10` (0..80), `tail-spacing=0.3` (0.1..4), `colors=silver`, `detail=-`, `break=-`, `volume=1` (0..2), `split=0.5` (0.15..0.9), `pieces=4` (2..8), `cross=3.5` (0.5..10)

### Flying Fish (`flying-fish`)

- **Echt:** Kleine buisjes die na de klap elk een eigen kant op zwemmen, als een school geschrokken visjes.
- **Techniek (beweging):** Na 6 ticks houdt elke ster een vaste snelheid en draait hij in kleine willekeurige bochten.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=6` (1..30), `stars=34` (1..400), `life=52` (4..300), `gravity=0` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=7` (0..80), `tail-spacing=0.35` (0.1..4), `colors=white,aqua`, `detail=-`, `break=-`, `volume=1` (0..2)

### Tourbillon / Spinner (`tourbillon`)

- **Echt:** Buisjes die om hun as tollen en daarbij draaiend opstijgen, met een kurkentrekker van vonken.
- **Techniek (beweging):** Elke ster draait een steeds iets wijdere cirkel om een as die langzaam omhoog en naar buiten gaat.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=7` (1..30), `stars=7` (1..400), `life=60` (4..300), `gravity=0` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=12` (0..80), `tail-spacing=0.22` (0.1..4), `colors=gold,silver`, `detail=-`, `break=-`, `volume=1` (0..2), `turns=5` (1..20)

### Farfalle (`farfalle`)

- **Echt:** Vlinderdasjes: buisjes die aan twee kanten tegelijk vonken spuiten en daardoor als een propeller rondtollen.
- **Techniek (beweging):** Langzaam vliegende sterren die elke tick aan twee tegenover elkaar liggende kanten een korte straal uitsturen, die ronddraait.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=8` (1..30), `stars=10` (1..400), `life=56` (4..300), `gravity=0.004` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=silver,gold`, `detail=-`, `break=-`, `volume=1` (0..2), `blade=1.6` (0.4..5)

### Serpent (`serpent`)

- **Echt:** Sterren die als slangen kronkelend naar buiten schieten en een golvend spoor achterlaten.
- **Techniek (beweging):** Elke ster vliegt recht, met een zijwaartse golf die steeds breder wordt.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=12` (1..30), `stars=14` (1..400), `life=50` (4..300), `gravity=0.006` (-0.05..0.2), `drag=0.94` (0.5..0.999), `trail=20` (0..80), `tail-spacing=0.25` (0.1..4), `colors=green>yellow`, `detail=-`, `break=-`, `volume=1` (0..2), `wiggle=1.1` (0.2..4)

### Go-getter (`go-getter`)

- **Echt:** Sterren met eigen voortstuwing: ze vallen eerst even, ontsteken dan en schieten er steeds sneller vandoor.
- **Techniek (beweging):** Zwakke uitstoot, 10 ticks later versnelt elke ster in zijn eigen richting; het spoor begint dan pas.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en gefluit.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=2.5` (1..30), `stars=16` (1..400), `life=48` (4..300), `gravity=0.01` (-0.05..0.2), `drag=0.96` (0.5..0.999), `trail=14` (0..80), `tail-spacing=0.3` (0.1..4), `colors=orange,cyan`, `detail=-`, `break=-`, `volume=1` (0..2), `thrust=0.028` (0.005..0.1)

### Bee / Hornet (`bee`)

- **Echt:** Een zwerm zoemende sterren die in korte, felle bochten door elkaar blijven vliegen.
- **Techniek (beweging):** Elke ster wordt naar een punt getrokken dat om het midden van de zwerm zwerft, met plotselinge rukken; zoemend geluid.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en luid gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=5` (1..30), `stars=30` (1..400), `life=80` (4..300), `gravity=0` (-0.05..0.2), `drag=0.86` (0.5..0.999), `trail=4` (0..80), `tail-spacing=0.4` (0.1..4), `colors=yellow,amber`, `detail=-`, `break=-`, `volume=1` (0..2)

### Whirlwind / Tornado (`whirlwind`)

- **Echt:** Een kolom van vonken die ronddraaiend omhoog gaat en naar boven toe wijder wordt.
- **Techniek (beweging):** Sterren starten na elkaar onderaan en klimmen in een spiraal waarvan de straal toeneemt met de hoogte.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** knal en gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=14` (3..120), `speed=1` (0.3..3), `size=5` (1..30), `stars=90` (1..400), `life=60` (4..300), `gravity=0` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=6` (0..80), `tail-spacing=0.6` (0.1..4), `colors=aqua>white`, `detail=-`, `break=-`, `volume=1` (0..2), `duration=70` (5..1200), `turns=3` (0.5..12)

## Flits, glitter en flikkering

### Strobe (`strobe`)

- **Echt:** Sterren die fel aan en uit flitsen, elk in hun eigen ritme, terwijl ze langzaam zakken.
- **Techniek (detail):** Elke ster is 2 van de 'rate' ticks aan, met een eigen startmoment, op volle helderheid.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=60` (1..400), `life=80` (4..300), `gravity=0.005` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=white`, `detail=-`, `break=-`, `volume=1` (0..2), `rate=7` (3..30)

### Glitter (`glitter`)

- **Echt:** Een spoor dat eerst donker is en waarvan de druppels even later een voor een opflitsen.
- **Techniek (detail):** De ster laat onzichtbare druppels los die na 6 tot 20 ticks kort wit of goud opflitsen.
- **Deeltjes:** TRAIL en FIREWORK. **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=46` (1..400), `life=60` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold`, `detail=-`, `break=-`, `volume=1` (0..2), `density=0.5` (0.05..1)

### Blink (`blink`)

- **Echt:** Alle sterren gaan tegelijk uit en weer aan, zodat de hele figuur knippert.
- **Techniek (detail):** Een gezamenlijke klok: iedere ster is op dezelfde ticks aan of uit (strobe is juist door elkaar).
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=70` (1..400), `life=72` (4..300), `gravity=0.006` (-0.05..0.2), `drag=0.92` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=green`, `detail=-`, `break=-`, `volume=1` (0..2), `blink=12` (4..60)

### Firefly (`firefly`)

- **Echt:** Losse lichtjes die langzaam aan- en uitgloeien en wat rondzweven, als vuurvliegjes.
- **Techniek (detail):** Na de klap zweven de sterren doelloos rond; elke ster gloeit in een eigen, traag ritme op.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=40` (1..400), `life=120` (4..300), `gravity=0.001` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=lime,yellow`, `detail=-`, `break=-`, `volume=1` (0..2)

### Flash (`flash`)

- **Echt:** Een korte, heel felle lichtflits; ook gebruikt als eind van elke ster.
- **Techniek (detail):** Elke ster eindigt in een lichtflits (het FLASH-deeltje) in zijn eigen kleur.
- **Deeltjes:** TRAIL en FLASH. **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Het FLASH-deeltje heeft een vaste grootte; Minecraft verlicht de omgeving niet mee.
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=18` (1..400), `life=30` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=white`, `detail=-`, `break=-`, `volume=1` (0..2)

## Vormen

### Ring (`ring`)

- **Echt:** Eén zuivere cirkel van sterren die steeds groter wordt.
- **Techniek (shell):** Sterren op gelijke hoeken in een vlak dat naar het publiek kantelt; alle sterren even snel.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=40` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=cyan`, `detail=-`, `break=-`, `volume=1` (0..2), `tilt=70` (-90..90)

### Double Ring (`double-ring`)

- **Echt:** Twee cirkels tegelijk, vaak gekruist en in twee kleuren.
- **Techniek (shell):** Twee even grote ringen die elkaar kruisen onder 'cross-angle' graden, elk een eigen kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=72` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=red,white`, `detail=-`, `break=-`, `volume=1` (0..2), `tilt=18` (-90..90), `cross-angle=80` (5..90)

### Heart (`heart`)

- **Echt:** Een hart dat rechtop in de lucht staat.
- **Techniek (shell):** De bekende hartkromme (sin³), gelijkmatig langs de lijn verdeeld.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=44` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=red`, `detail=-`, `break=-`, `volume=1` (0..2)

### Smiley (`smiley`)

- **Echt:** Een lachend gezicht: een ring met twee ogen en een mond.
- **Techniek (shell):** Een rechtopstaande ring plus twee ogen (dikke sterren) en een boog; ogen en mond in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=60` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=yellow,white`, `detail=-`, `break=-`, `volume=1` (0..2)

### Star (`star`)

- **Echt:** Een vijfpuntige ster.
- **Techniek (shell):** Tien hoekpunten (buiten 1, binnen 0,4), sterren gelijk over de lijnen verdeeld.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=60` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold`, `detail=-`, `break=-`, `volume=1` (0..2)

### Saturn (`saturn`)

- **Echt:** Een bol met een ring eromheen, zoals de planeet.
- **Techniek (shell):** Een kleine bol (helft van de straal) en een schuine ring op de volle straal in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=96` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold,cyan`, `detail=-`, `break=-`, `volume=1` (0..2), `tilt=12` (-90..90)

### Bowtie (`bowtie`)

- **Echt:** Een strik: twee driehoeken met de punten tegen elkaar en een knoop in het midden.
- **Techniek (shell):** Twee gesloten driehoeken die elkaar in het midden raken; de knoop is een klein groepje in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=60` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=magenta,white`, `detail=-`, `break=-`, `volume=1` (0..2)

### Butterfly (`butterfly`)

- **Echt:** Een vlinder met vier vleugels; mooie vlinders klappen een beetje met hun vleugels.
- **Techniek (shell):** De vlinderkromme van Fay; de vleugels staan elk schuin naar voren, zodat het van opzij ook diepte heeft. Het lijf is een lijn in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=84` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=orange,white`, `detail=-`, `break=-`, `volume=1` (0..2)

### Clover (`clover`)

- **Echt:** Een klavertjevier: vier hartvormige blaadjes en een steeltje.
- **Techniek (shell):** Vier blaadjes (r = |sin 2a|, met een deukje in de top) en een gebogen steel in de tweede kleur.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=72` (1..400), `life=36` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=green,lime`, `detail=-`, `break=-`, `volume=1` (0..2)

### 3D Cube (`cube`)

- **Echt:** Een ruimtelijke kubus van sterren (komt vrijwel alleen in ontwerpen en computershows voor).
- **Techniek (shell):** Sterren gelijk verdeeld over de twaalf ribben van een kubus die een kwart gedraaid en licht gekanteld is.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Beperkt door Minecraft-techniek (Minecraft-interpretatie). **Beperking:** Alleen herkenbaar terwijl hij groeit; de zwaartekracht trekt hem daarna scheef.
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=96` (1..400), `life=36` (4..300), `gravity=0.004` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=cyan`, `detail=-`, `break=-`, `volume=1` (0..2)

### 3D Cylinder (`cylinder`)

- **Echt:** Een ruimtelijke koker van sterren, net als de kubus vooral een ontwerpvorm.
- **Techniek (shell):** Twee ringen boven elkaar, verbonden door acht rechte lijnen.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift en knal.
- **Status:** Beperkt door Minecraft-techniek (Minecraft-interpretatie). **Beperking:** Zie 3D Cube.
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=96` (1..400), `life=36` (4..300), `gravity=0.004` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=0` (0..80), `tail-spacing=0.55` (0.1..4), `colors=purple,white`, `detail=-`, `break=-`, `volume=1` (0..2)

## Opstijgend en grond

### Comet (`comet`)

- **Echt:** Eén grote gloeiende ster die met een dikke staart omhoog gaat en onderweg opbrandt.
- **Techniek (grond):** Een ster van vijf stippen met een breed, lang nagloeiend spoor; geen explosie. Op zijn hoogste punt is hij op.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** lift.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=26` (3..120), `speed=1` (0.3..3), `colors=gold`, `trail=22` (1..80), `tail-spacing=0.22` (0.1..4), `detail=-`, `volume=1` (0..2)

### Mine (`mine`)

- **Echt:** Alles tegelijk vanaf de grond: een bundel sterren schiet als een omgekeerde kegel omhoog.
- **Techniek (grond):** Alle sterren in één tick uit de buis binnen 'spread' graden, met verschillende snelheid, zodat er een zuil ontstaat.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** doffe klap.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `size=16` (1..30), `stars=60` (1..400), `spread=16` (0..80), `life=34` (4..300), `gravity=0.02` (-0.05..0.2), `drag=0.91` (0.5..0.999), `trail=5` (0..80), `colors=green,white`, `detail=-`, `volume=1` (0..2)

### Fountain (`fountain`)

- **Echt:** Een fontein van vonken die minutenlang kan sproeien; de vonken vallen in een boog terug.
- **Techniek (grond):** Elke tick een paar losse sterren binnen 'spread' graden die door de zwaartekracht terugvallen.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** sissen.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `size=6` (1..30), `duration=100` (5..1200), `intensity=1` (0.1..4), `spread=18` (0..80), `life=26` (4..100), `gravity=0.035` (0..0.2), `colors=gold>charcoal`, `detail=-`, `volume=1` (0..2)

### Gerb (`gerb`)

- **Echt:** Een strakke, krachtige straal vonken van een paar meter: smal, fel en overal even hoog.
- **Techniek (grond):** Elke vonk is één stip die in 8 ticks van de mond naar de top schiet; geen losse beweging, dus een strakke straal.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** straal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `size=5` (1..30), `duration=100` (5..1200), `intensity=1` (0.1..4), `spread=5` (0..45), `colors=silver,white`, `volume=1` (0..2)

### Lancework / Set Piece (`lancework`)

- **Echt:** Een frame vol kleine brandende staafjes (lances) dat een tekst of figuur vormt.
- **Techniek (grond):** Een tekst (letters van 5 bij 7) of figuur (heart, star, ring) van vaste gloeiende stippen; van links naar rechts aangestoken, met druppelende vonken.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** sissen.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Alleen A-Z, 0-9 en ! ? - + # . & :
- **Parameters:** `text=KMC`, `scale=0.5` (0.2..3), `duration=140` (5..1200), `colors=white,gold`, `volume=1` (0..2)

### Catherine Wheel / Sun (`catherine-wheel`)

- **Echt:** Een wiel dat door zijn eigen stralen ronddraait en een zon van vonken om zich heen gooit.
- **Techniek (grond):** 'arms' stralen op een draaiend wiel dat naar het publiek staat; vonken vliegen langs de rand weg en het wiel komt op gang en loopt uit.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** straal en gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `size=5` (1..30), `duration=140` (5..1200), `intensity=1` (0.1..4), `arms=4` (1..12), `spin=14` (-60..60), `height=6` (1..60), `colors=gold,silver`, `volume=1` (0..2)

### Girandola (`girandola`)

- **Echt:** Een liggend draaiend wiel dat zichzelf met een krans van vonken de lucht in tilt.
- **Techniek (grond):** Een platte, snel draaiende ring die eerst ter plekke op toeren komt, dan versneld opstijgt en vonken naar beneden en buiten werpt; bovenaan springt hij open.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** gezoem, straal en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=28` (3..120), `size=3` (1..30), `duration=80` (5..1200), `intensity=1` (0.1..4), `arms=6` (2..16), `colors=silver,gold`, `volume=1` (0..2)

### Aquacarpets / Water Shells (`aquacarpet`)

- **Echt:** Bommen die over het water worden geschoten en daar openen als halve bollen, die zich in het water spiegelen.
- **Techniek (grond):** 'shots' lage worpen opzij; waar ze het water raken opent een halve bol met waterspetters. Zet de launcher op waterhoogte.
- **Deeltjes:** TRAIL en SPLASH. **Geluid:** lift, klap en gespetter.
- **Status:** Beperkt door Minecraft-techniek (Minecraft-interpretatie). **Beperking:** Zoekt zelf geen water en spiegelt niet: Minecraft weerspiegelt deeltjes niet in water.
- **Parameters:** `size=6` (1..30), `shots=5` (1..15), `width=14` (2..60), `gap=4` (0..40), `stars=40` (1..200), `life=30` (4..200), `gravity=0.012` (-0.05..0.2), `trail=4` (0..80), `colors=cyan,white`, `volume=1` (0..2)

## Geluid

### Crackling / Dragon Eggs (`crackling`)

- **Echt:** Elke ster eindigt in een wolkje knetterende korreltjes ('dragon eggs').
- **Techniek (detail):** Aan het eind van elke ster 5 kleine flitsjes verspreid over 12 ticks; het geluid klinkt een paar keer per tick, niet per korrel.
- **Deeltjes:** TRAIL en FIREWORK. **Geluid:** knetteren.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `size=9` (1..30), `stars=54` (1..400), `life=32` (4..300), `gravity=0.012` (-0.05..0.2), `drag=0.9` (0.5..0.999), `trail=6` (0..80), `tail-spacing=0.55` (0.1..4), `colors=gold`, `detail=-`, `break=-`, `volume=1` (0..2), `eggs=5` (1..20)

### Salute / Report / Maroon (`salute`)

- **Echt:** Een enkele harde knal met een korte witte flits, zonder sterren.
- **Techniek (geluid):** Lift, dan op het hoogste punt één flits en een heel harde, droge knal met rook.
- **Deeltjes:** FLASH en rook. **Geluid:** harde knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).
- **Parameters:** `height=26` (3..120), `speed=1` (0.3..3), `pitch=1` (0.5..2), `volume=1` (0..2)

### Titanium Salute (`titanium-salute`)

- **Echt:** Een salute met titanium: knal én een wolk felle witte vonken die alle kanten op spat.
- **Techniek (geluid):** Als de salute, plus een bol van heel snelle, kort brandende witte sterren en elektrische vonken.
- **Deeltjes:** FLASH, TRAIL en ELECTRIC_SPARK. **Geluid:** harde knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).
- **Parameters:** `height=26` (3..120), `speed=1` (0.3..3), `pitch=1` (0.5..2), `size=6` (1..30), `stars=70` (1..300), `life=12` (4..60), `drag=0.75` (0.5..0.99), `colors=white,silver`, `volume=1` (0..2)

### Whistle / Screamer (`whistle`)

- **Echt:** Een gillende fluit die tijdens het stijgen van toon verandert.
- **Techniek (geluid):** Een dunne zilveren streep omhoog; elke 3 ticks hetzelfde fluitgeluid op een iets lagere toon.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** fluit.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).
- **Parameters:** `height=30` (3..120), `speed=1` (0.3..3), `pitch=1.6` (0.5..2), `colors=silver`, `volume=1` (0..2)

### Hummer (`hummer`)

- **Echt:** Een tollend buisje dat een zware, zoemende bromtoon maakt.
- **Techniek (geluid):** Een ster die in een strakke spiraal opstijgt; elke 6 ticks een bromtoon die langzaam hoger wordt.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** gezoem.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).
- **Parameters:** `height=22` (3..120), `speed=0.7` (0.3..3), `pitch=1` (0.5..2), `colors=gold`, `volume=1` (0..2)

### Sizzle (`sizzle`)

- **Echt:** Een langgerekt sissen, als vet in een pan, van een langzaam zakkende wolk vonken.
- **Techniek (geluid):** Na een zachte klap zakt een kleine wolk flonkerende puntjes; daarbij klinkt doorlopend gesis dat wegsterft.
- **Deeltjes:** TRAIL (gloeiende RGB-stippen). **Geluid:** sissen.
- **Status:** Technisch getest (vorm en beweging herkenbaar). **Beperking:** Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).
- **Parameters:** `height=24` (3..120), `speed=1` (0.3..3), `pitch=1` (0.5..2), `size=5` (1..30), `duration=70` (5..1200), `intensity=1` (0.1..4), `colors=silver,gold`, `volume=1` (0..2)

## Afvuurpatronen en combinaties

### I-shape (`i-shape`)

- **Echt:** Alle schoten recht omhoog, na elkaar.
- **Techniek (patroon):** 'shots' schoten zonder hoek, 'gap' ticks uit elkaar.
- **Deeltjes:** die van het gekozen effect. **Geluid:** die van het gekozen effect.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=comet`, `shots=5` (1..60), `gap=8` (0..60)

### V-shape (`v-shape`)

- **Echt:** Steeds twee schoten tegelijk, schuin naar links en rechts.
- **Techniek (patroon):** Paren op -angle en +angle, 'repeat' keer.
- **Deeltjes:** die van het gekozen effect. **Geluid:** die van het gekozen effect.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=comet`, `angle=25` (0..80), `repeat=3` (1..30), `gap=12` (0..60)

### W-shape (`w-shape`)

- **Echt:** Vier schoten tegelijk: twee V's in elkaar.
- **Techniek (patroon):** Vier hoeken: -angle, -angle/3, angle/3 en angle.
- **Deeltjes:** die van het gekozen effect. **Geluid:** die van het gekozen effect.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=comet`, `angle=33` (0..80), `repeat=3` (1..30), `gap=14` (0..60)

### Fan (`fan`)

- **Echt:** Een waaier: veel schoten tegelijk onder verschillende hoeken.
- **Techniek (patroon):** 'shots' schoten gelijk verdeeld van -angle tot +angle; met 'gap' groter dan 0 gaat de waaier van links naar rechts open.
- **Deeltjes:** die van het gekozen effect. **Geluid:** die van het gekozen effect.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=comet`, `shots=9` (1..60), `angle=45` (0..80), `gap=0` (0..60), `repeat=1` (1..30), `rest=24` (1..200)

### Z-shape (`z-shape`)

- **Echt:** De schoten vegen heen en weer: van links naar rechts, terug, en weer heen.
- **Techniek (patroon):** Rijen van 'shots' schoten na elkaar, elke rij in de andere richting.
- **Deeltjes:** die van het gekozen effect. **Geluid:** die van het gekozen effect.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=comet`, `shots=7` (1..60), `angle=35` (0..80), `repeat=3` (1..30), `gap=3` (0..60)

### Multi-break (`multi-break`)

- **Echt:** Eén bom die meerdere keren achter elkaar opengaat, elke keer een stuk verder.
- **Techniek (combinatie):** De bom opent op 'height' en vliegt door: 'breaks' keer het gekozen effect, telkens 'step' blokken hoger en in de volgende kleur uit 'colors'.
- **Deeltjes:** die van het gekozen effect. **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `height=22` (3..120), `speed=1` (0.3..3), `effect=peony`, `breaks=3` (2..10), `gap=9` (0..60), `step=5` (0..20), `colors=red,white,blue`, `volume=1` (0..2)

### Salvo / Finale (`salvo`)

- **Echt:** De finale: steeds sneller en voller, tot de hele lucht vol is, en dan een paar harde klappen.
- **Techniek (combinatie):** 'shots' keer het gekozen effect met willekeurige hoek en hoogte; de tussentijd wordt steeds korter. Daarna 'final-shots' keer 'finish'.
- **Deeltjes:** die van het gekozen effect. **Geluid:** lift en knal.
- **Status:** Technisch getest (vorm en beweging herkenbaar).
- **Parameters:** `effect=brocade`, `shots=18` (1..60), `angle=30` (0..80), `over=100` (10..1200), `height=30` (3..120), `colors=gold,red,white,blue`, `finish=titanium-salute`, `final-shots=4` (0..20)

