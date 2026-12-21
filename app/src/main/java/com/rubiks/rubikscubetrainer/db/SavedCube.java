package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.Cube;
import com.rubiks.rubikscubetrainer.GLRenderer;
import com.rubiks.rubikscubetrainer.GLTextures;
import com.rubiks.rubikscubetrainer.Rectangle;
import org.json.JSONException;

/** Displays an existing arrangement of stickers from a scan or game history. */
public class SavedCube extends Cube {
    public SavedCube(GLTextures textures, String[] colors) throws JSONException {
        super(textures);
        for (int i = 0; i < colors.length; i++) {
            int texture = textures.getTextureIdforResource(textureFor(colors[i]));
            parts.get(i).setRectangle(new Rectangle(quad, texture));
        }
    }

    static boolean canDisplay(String[] colors) {
        if (colors == null || colors.length != 54) return false;
        for (String color : colors) {
            if (color == null || color.length() != 1 || "WRGBYO".indexOf(color.charAt(0)) < 0) {
                return false;
            }
        }
        return true;
    }

    private String textureFor(String color) {
        switch (color) {
            case "W": return GLRenderer.WHITE;
            case "R": return GLRenderer.RED;
            case "G": return GLRenderer.GREEN;
            case "B": return GLRenderer.BLUE;
            case "Y": return GLRenderer.YELLOW;
            case "O": return GLRenderer.ORANGE;
            default: throw new IllegalArgumentException("Invalid sticker color");
        }
    }
}
