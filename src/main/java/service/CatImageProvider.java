
package service;

import model.CatMood;

import java.util.Map;

public class CatImageProvider {

    private static final Map<CatMood, String> CAT_IMAGES = Map.of(
            CatMood.HAPPY, "https://cdn2.thecatapi.com/images/MTY2MDIwMw.jpg",
            CatMood.SLEEPY, "https://cdn2.thecatapi.com/images/6em.jpg",
            CatMood.SAD, "https://cdn2.thecatapi.com/images/247.jpg"
    );

    public String getImage(CatMood mood) {
        return CAT_IMAGES.get(mood);
    }
}
