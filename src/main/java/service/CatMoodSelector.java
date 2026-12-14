
package service;

import model.CatMood;

public class CatMoodSelector {

    public CatMood getMood(double accuracy) {

        if (accuracy >= 80) {
            return CatMood.HAPPY;
        }

        if (accuracy >= 50) {
            return CatMood.SLEEPY;
        }

        return CatMood.SAD;
    }
}
