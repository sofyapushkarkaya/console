
package logic;

import data.StatementData;
import model.Statement;
import model.ReportStep;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class UserSession {

    private final String userId;

    private List<Integer> unaskedIds;
    private List<Integer> askedIds;

    private Statement currentStatement;
    private int correctAnswers = 0;
    private int totalAnswers = 0;
    private int wrongStreak = 0;
    private boolean awaitingCategoryChoice = false;

    private Difficulty difficulty = Difficulty.NORMAL;
    private long questionStartTime = 0;
    private boolean awaitingDifficultyChoice = false;
    private String tempCategory;

    // Поэтапное добавление факта
    private FactStep addFactStep = FactStep.DO_NOTHING;
    private String tempFactText;
    private boolean tempIsTrue;

    // Жалобы
    private ReportStep reportStep = ReportStep.DO_NOTHING;
    private String reportType;
    private Integer reportedStatementId;
    private Integer currentStatementId;

    // Режим Daily Facts
    private boolean answeringDailyFact = false;

    // Сохранённый контекст обычной игры
    private List<Integer> savedUnaskedIds;
    private List<Integer> savedAskedIds;
    private Statement savedCurrentStatement;
    private Integer savedCurrentStatementId;

    private int savedCorrectAnswers;
    private int savedTotalAnswers;
    private int savedWrongStreak;

    public void saveGameContext() {
        savedUnaskedIds = unaskedIds == null
                ? null : new ArrayList<>(unaskedIds);

        savedAskedIds = askedIds == null
                ? null : new ArrayList<>(askedIds);

        savedCurrentStatement = currentStatement;
        savedCurrentStatementId = currentStatementId;

        savedCorrectAnswers = correctAnswers;
        savedTotalAnswers = totalAnswers;
        savedWrongStreak = wrongStreak;

        savedDifficulty = difficulty;
    }
    public boolean restoreGameContext() {
        if (savedUnaskedIds == null && savedAskedIds == null) {
            return false;
        }

        unaskedIds = savedUnaskedIds == null
                ? null : new ArrayList<>(savedUnaskedIds);

        askedIds = savedAskedIds == null
                ? null : new ArrayList<>(savedAskedIds);

        currentStatement = savedCurrentStatement;
        currentStatementId = savedCurrentStatementId;

        correctAnswers = savedCorrectAnswers;
        totalAnswers = savedTotalAnswers;
        wrongStreak = savedWrongStreak;

        difficulty = savedDifficulty;

        answeringDailyFact = false;
        resetTimer();

        // Очищаем сохранённые данные после восстановления
        savedUnaskedIds = null;
        savedAskedIds = null;
        savedCurrentStatement = null;
        savedCurrentStatementId = null;

        return true;
    }

    private Difficulty savedDifficulty;

    public UserSession(String userId) {
        this.userId = userId;
    }

    public Integer getCurrentStatementId() {
        return currentStatementId;
    }

    public ReportStep getReportStep() {
        return reportStep;
    }

    public void setReportStep(ReportStep reportStep) {
        this.reportStep = reportStep;
    }

    public String getReportType() {
        return reportType;
    }

    public void setReportType(String reportType) {
        this.reportType = reportType;
    }

    public Integer getReportedStatementId() {
        return reportedStatementId;
    }

    public void setReportedStatementId(Integer reportedStatementId) {
        this.reportedStatementId = reportedStatementId;
    }

    public FactStep getAddFactStep() {
        return addFactStep;
    }

    public void setAddFactStep(FactStep addFactStep) {
        this.addFactStep = addFactStep;
    }

    public String getTempCategory() {
        return tempCategory;
    }

    public void setTempCategory(String tempCategory) {
        this.tempCategory = tempCategory;
    }

    public String getTempFactText() {
        return tempFactText;
    }

    public void setTempFactText(String tempFactText) {
        this.tempFactText = tempFactText;
    }

    public boolean isTempIsTrue() {
        return tempIsTrue;
    }

    public void setTempIsTrue(boolean tempIsTrue) {
        this.tempIsTrue = tempIsTrue;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public boolean isAwaitingDifficultyChoice() {
        return awaitingDifficultyChoice;
    }

    public void setAwaitingDifficultyChoice(boolean awaitingDifficultyChoice) {
        this.awaitingDifficultyChoice = awaitingDifficultyChoice;
    }

    public boolean isAnsweringDailyFact() {
        return answeringDailyFact;
    }

    public void setAnsweringDailyFact(boolean answeringDailyFact) {
        this.answeringDailyFact = answeringDailyFact;
    }

    public void startTimer() {
        this.questionStartTime = System.currentTimeMillis();
    }

    public boolean isTimeOut() {
        if (difficulty != Difficulty.HARD) return false;
        if (questionStartTime == 0) return false;

        long elapsed = System.currentTimeMillis() - questionStartTime;
        return elapsed > 15000;
    }

    public void resetTimer() {
        this.questionStartTime = 0;
    }

    public void startGame(List<Integer> availableIds) {
        this.unaskedIds = new ArrayList<>(availableIds);
        this.askedIds = new ArrayList<>();
        this.currentStatement = null;
    }

    public void resetGame() {
        this.unaskedIds = null;
        this.askedIds = null;
        this.currentStatement = null;
        this.currentStatementId = null;
        this.awaitingCategoryChoice = true;
        this.addFactStep = FactStep.DO_NOTHING;
        this.tempFactText = null;
        this.tempIsTrue = false;
        this.difficulty = Difficulty.NORMAL;
        this.awaitingDifficultyChoice = false;
        this.tempCategory = null;
        this.answeringDailyFact = false;
        resetTimer();
    }

    public boolean isGameStarted() {
        return unaskedIds != null;
    }

    public boolean hasStatements() {
        return unaskedIds != null &&
                (!unaskedIds.isEmpty() || !askedIds.isEmpty());
    }

    public Statement getNextStatement() {
        if (unaskedIds == null) return null;

        if (unaskedIds.isEmpty()) {
            if (askedIds.isEmpty()) return null;

            unaskedIds = new ArrayList<>(askedIds);
            askedIds.clear();
            Collections.shuffle(unaskedIds);
        }

        int nextId = unaskedIds.remove(0);
        askedIds.add(nextId);

        currentStatementId = nextId;
        currentStatement = StatementData.getStatementById(nextId);

        return currentStatement;
    }

    public Statement getCurrentStatement() {
        return currentStatement;
    }

    public void setCurrentStatement(Statement currentStatement) {
        this.currentStatement = currentStatement;
    }

    public int getCorrectAnswers() {
        return correctAnswers;
    }

    public int getTotalAnswers() {
        return totalAnswers;
    }

    public void incrementCorrectAnswers() {
        this.correctAnswers++;
    }

    public void incrementTotalAnswers() {
        this.totalAnswers++;
    }

    public int getWrongStreak() {
        return wrongStreak;
    }

    public void setWrongStreak(int wrongStreak) {
        this.wrongStreak = wrongStreak;
    }

    public boolean isAwaitingCategoryChoice() {
        return awaitingCategoryChoice;
    }

    public void setAwaitingCategoryChoice(boolean awaitingCategoryChoice) {
        this.awaitingCategoryChoice = awaitingCategoryChoice;
    }

    public void resetStats() {
        this.correctAnswers = 0;
        this.totalAnswers = 0;
        this.wrongStreak = 0;
    }
}
