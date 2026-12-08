package service;

import model.CatMood;

import java.util.Map;

public class CatImageProvider {

    private static final Map<CatMood, String> CAT_IMAGES = Map.of(
            CatMood.HAPPY, "MTY2MDIwMw",
            CatMood.SLEEPY, "6em",
            CatMood.SAD, "247"
    );

    public String getImageId(CatMood mood) {
        return CAT_IMAGES.get(mood);
    }
}