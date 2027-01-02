package dev.sevenix;

import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** The client's mark in front of a name. */
public final class Badge {
    private static final Style FONT = Style.EMPTY
            .withFont(new StyleSpriteSource.Font(Identifier.of("sevenix", "badge")))
            .withColor(0xFFFFFF);

    private Badge() {}

    public static Text before(Text name) {
        MutableText text = Text.empty();
        text.append(Text.literal("\ue001").setStyle(FONT));
        text.append(Text.literal(" "));
        return text.append(name);
    }
}
