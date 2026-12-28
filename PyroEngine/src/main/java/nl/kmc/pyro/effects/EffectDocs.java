package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

/** Writes the overview of all effects from the library itself, so it can never be about something else. */
public final class EffectDocs {

    private EffectDocs() { }

    public static String markdown(EffectLibrary lib) {
        StringBuilder b = new StringBuilder("""
                # Pyro Engine: alle effecten

                Dit bestand wordt gemaakt uit de code (`EffectDocs`) en in de tests vergeleken; pas het niet met de hand aan.

                **Status.** "Technisch getest" betekent: het effect start, eindigt, blijft binnen zijn grenzen en verschilt van alle andere
                (unit-tests), en de vorm is bekeken in een tekening van de berekende stippen. Niemand heeft het nog in een echte Minecraft-client
                beoordeeld. Dat doe jij: `/pyro rate <effect> visueel_beoordeeld` of `goedgekeurd`; dat oordeel staat in `plugins/PyroEngine/results.yml`.

                **Volgende stap voor elk effect:** in de testarena bekijken, vergelijken met een video van het echte effect en zo nodig de standaardwaarden bijstellen.

                """);
        for (EffectInfo.Group g : EffectInfo.Group.values()) {
            b.append("## ").append(g.title).append("\n\n");
            for (Effect e : lib.in(g)) {
                EffectInfo i = e.info();
                boolean own = i.likeness == EffectInfo.Likeness.INTERPRETATION;
                b.append("### ").append(i.name).append(" (`").append(i.id).append("`)\n\n");
                b.append("- **Echt:** ").append(i.real).append('\n');
                b.append("- **Techniek (").append(e.kind()).append("):** ").append(i.how).append('\n');
                b.append("- **Deeltjes:** ").append(i.particles).append(". **Geluid:** ").append(i.sounds).append(".\n");
                b.append("- **Status:** ").append(own ? "Beperkt door Minecraft-techniek" : "Technisch getest").append(" (").append(i.likeness.title).append(").");
                if (!i.limits.isEmpty()) b.append(" **Beperking:** ").append(i.limits);
                b.append("\n- **Parameters:** ");
                String sep = "";
                for (ParamSpec p : i.params().values()) {
                    b.append(sep).append('`').append(p.name()).append('=');
                    if (p.type() == ParamSpec.Type.NUMBER) b.append(ParamSpec.fmt((Double) p.def())).append("` (").append(ParamSpec.fmt(p.min())).append("..").append(ParamSpec.fmt(p.max())).append(')');
                    else b.append(String.valueOf(p.def()).isEmpty() ? "-" : p.def()).append('`');
                    sep = ", ";
                }
                b.append("\n\n");
            }
        }
        return b.toString();
    }
}
