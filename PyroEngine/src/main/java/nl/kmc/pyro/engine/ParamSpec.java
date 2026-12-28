package nl.kmc.pyro.engine;

/** One setting of an effect: what it is, what is normal and what is allowed. */
public record ParamSpec(String name, Type type, Object def, double min, double max, String help) {

    public enum Type { NUMBER, COLORS, EFFECT, DETAIL, TEXT }

    public static ParamSpec num(String name, double def, double min, double max, String help) { return new ParamSpec(name, Type.NUMBER, def, min, max, help); }
    public static ParamSpec text(String name, Type type, String def, String help) { return new ParamSpec(name, type, def, 0, 0, help); }

    public ParamSpec withDefault(Object d) { return new ParamSpec(name, type, type == Type.NUMBER ? ((Number) d).doubleValue() : d, min, max, help); }

    /** Checks a value and turns it into the right type. @throws IllegalArgumentException with a clear Dutch message */
    public Object read(Object raw, EffectLibrary lib) {
        String s = String.valueOf(raw).trim();
        switch (type) {
            case NUMBER -> {
                double d;
                try { d = Double.parseDouble(s); } catch (NumberFormatException e) { throw new IllegalArgumentException(name + ": '" + s + "' is geen getal"); }
                if (!(d >= min && d <= max)) throw new IllegalArgumentException(name + ": " + s + " valt buiten " + fmt(min) + " tot " + fmt(max));
                return d;
            }
            case COLORS -> {
                try { Palette.parse(s); } catch (IllegalArgumentException e) { throw new IllegalArgumentException(name + ": " + e.getMessage()); }
                return s;
            }
            case EFFECT, DETAIL -> {
                if (s.isEmpty() || s.equalsIgnoreCase("none")) return "";
                for (String one : type == Type.DETAIL ? s.split("\\+") : new String[]{s}) {
                    Effect e = lib.get(one.trim());
                    if (e == null) throw new IllegalArgumentException(name + ": effect '" + one.trim() + "' bestaat niet");
                    if (type == Type.DETAIL && !(e instanceof Effect.Detail)) throw new IllegalArgumentException(name + ": '" + one.trim() + "' is geen detail (strobe, glitter, crackling ...)");
                }
                return s.toLowerCase(java.util.Locale.ROOT);
            }
            default -> {
                if (s.length() > 64) throw new IllegalArgumentException(name + ": hoogstens 64 tekens");
                return s;
            }
        }
    }

    public static String fmt(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
}
