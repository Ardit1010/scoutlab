package ch.scoutlab.domain;

public enum Position {
    GOALKEEPER("Gardien"), DEFENDER("Defenseur"), MIDFIELDER("Milieu"), ATTACKER("Attaquant");

    private final String label;

    Position(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Convertit les valeurs d'API-Football ("Midfielder" ou "M") en enum. */
    public static Position fromApi(String value) {
        if (value == null || value.isBlank()) return null;
        return switch (Character.toUpperCase(value.charAt(0))) {
            case 'G' -> GOALKEEPER;
            case 'D' -> DEFENDER;
            case 'M' -> MIDFIELDER;
            case 'A', 'F' -> ATTACKER;
            default -> null;
        };
    }
}
