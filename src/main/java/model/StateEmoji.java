package model;

public enum StateEmoji {
    OK("✅"),
    CROSS("❌"),
    GIVEUP("🏳️");

    private final String emoji;

    StateEmoji(String emoji) {
        this.emoji = emoji;
    }

    public String getEmoji() {
        return emoji;
    }
}