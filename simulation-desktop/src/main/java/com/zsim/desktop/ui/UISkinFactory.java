package com.zsim.desktop.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;

public final class UISkinFactory {

    private UISkinFactory() {
    }

    public static Skin create() {

        Skin skin = new Skin();

        BitmapFont font = new BitmapFont();

        skin.add("default-font", font);

        Pixmap pixmap = new Pixmap(
                1, 1, Pixmap.Format.RGBA8888
        );

        pixmap.setColor(Color.WHITE);
        pixmap.fill();

        Texture texture = new Texture(pixmap);

        pixmap.dispose();

        skin.add("white", texture);

        Label.LabelStyle labelStyle =
                new Label.LabelStyle(
                        font,
                        Color.valueOf("E2E8DF")
                );

        skin.add("default", labelStyle);

        TextButton.TextButtonStyle buttonStyle =
                new TextButton.TextButtonStyle();

        buttonStyle.font = font;
        buttonStyle.fontColor = Color.WHITE;
        buttonStyle.disabledFontColor = Color.GRAY;

        buttonStyle.up = skin.newDrawable(
                "white", Color.valueOf("304238")
        );

        buttonStyle.over = skin.newDrawable(
                "white", Color.valueOf("435A4B")
        );

        buttonStyle.down = skin.newDrawable(
                "white", Color.valueOf("587360")
        );

        buttonStyle.disabled = skin.newDrawable(
                "white", Color.valueOf("292D2B")
        );

        skin.add("default", buttonStyle);

        TextField.TextFieldStyle fieldStyle =
                new TextField.TextFieldStyle();

        fieldStyle.font = font;
        fieldStyle.fontColor = Color.WHITE;

        fieldStyle.background = skin.newDrawable(
                "white", Color.valueOf("26322C")
        );

        fieldStyle.cursor = skin.newDrawable(
                "white", Color.WHITE
        );

        fieldStyle.cursor.setMinWidth(2);

        fieldStyle.selection = skin.newDrawable(
                "white", Color.valueOf("537A63")
        );

        skin.add("default", fieldStyle);

        return skin;
    }
}
