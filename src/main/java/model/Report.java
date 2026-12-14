package model;

public class Report {

    private final String userId;
    private final String type;
    private final Integer statementId;
    private final String description;

    public Report(String userId, String type,
                  Integer statementId, String description) {
        this.userId = userId;
        this.type = type;
        this.statementId = statementId;
        this.description = description;
    }

    public String getUserId() {
        return userId;
    }

    public String getType() {
        return type;
    }

    public Integer getStatementId() {
        return statementId;
    }

    public String getDescription() {
        return description;
    }
}