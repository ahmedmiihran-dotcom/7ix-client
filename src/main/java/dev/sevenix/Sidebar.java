package dev.sevenix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;

/** The server's sidebar scoreboard as a HUD element that can be moved, resized and recoloured. */
public final class Sidebar {
    private record Row(Text name, Text score) {}

    private Sidebar() {}

    public static int[] render(DrawContext context, MinecraftClient client, Module module) {
        if (Modules.get("hidescoreboard").enabled) return new int[] {0, 0};
        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = objective(client, scoreboard);
        Text title;
        List<Row> rows = new ArrayList<>();
        if (objective != null) {
            title = Draw.inFont(objective.getDisplayName());
            NumberFormat format = objective.getNumberFormatOr(StyledNumberFormat.RED);
            scoreboard.getScoreboardEntries(objective).stream()
                    .filter(entry -> !entry.hidden())
                    .sorted(Comparator.comparingInt(ScoreboardEntry::value).reversed()
                            .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER))
                    .limit(15)
                    .forEach(entry -> rows.add(new Row(
                            Draw.inFont(Team.decorateName(
                                    scoreboard.getScoreHolderTeam(entry.owner()), entry.name())),
                            Draw.inFont(entry.formatted(format)))));
        } else if (client.currentScreen instanceof HudEditorScreen) {
            // Something to drag when the world has no scoreboard.
            title = Draw.inFont(Text.literal("Scoreboard"));
            rows.add(new Row(Draw.inFont(Text.literal("Player one")), Draw.inFont(Text.literal("12"))));
            rows.add(new Row(Draw.inFont(Text.literal("Player two")), Draw.inFont(Text.literal("7"))));
        } else {
            return new int[] {0, 0};
        }

        int width = client.textRenderer.getWidth(title);
        for (Row row : rows) {
            width = Math.max(width,
                    client.textRenderer.getWidth(row.name()) + 10 + client.textRenderer.getWidth(row.score()));
        }
        width += 8;
        int height = rows.size() * 10 + 15;
        if (module.background) Draw.round(context, 0, 0, width, height, 5, module.bgColor);
        context.drawText(client.textRenderer, title, (width - client.textRenderer.getWidth(title)) / 2, 3,
                module.color, false);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = 14 + i * 10;
            context.drawText(client.textRenderer, row.name(), 4, y, module.color, false);
            context.drawText(client.textRenderer, row.score(),
                    width - 4 - client.textRenderer.getWidth(row.score()), y, module.color, false);
        }
        return new int[] {width, height};
    }

    /** Team-coloured sidebars take priority over the shared one, as in the game itself. */
    private static ScoreboardObjective objective(MinecraftClient client, Scoreboard scoreboard) {
        Team team = scoreboard.getScoreHolderTeam(client.player.getNameForScoreboard());
        if (team != null) {
            ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(team.getColor());
            if (slot != null) {
                ScoreboardObjective own = scoreboard.getObjectiveForSlot(slot);
                if (own != null) return own;
            }
        }
        return scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
    }
}
