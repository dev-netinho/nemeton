package dev.nemeton.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ChatHelpFormatter {
    private static final TextColor EMERALD = TextColor.color(0x4ADE80);
    private static final TextColor AMBER = TextColor.color(0xF5B349);
    private static final TextColor SKY = TextColor.color(0x38BDF8);
    private static final Component RULE = Component.text("────────────────────────────────────────", NamedTextColor.DARK_GRAY);

    private ChatHelpFormatter() {}

    public record Entry(String command, String description, String suggest) {
        public Entry {
            Objects.requireNonNull(command);
            Objects.requireNonNull(description);
            Objects.requireNonNull(suggest);
        }

        public static Entry of(String command, String description, String suggest) {
            return new Entry(command, description, suggest);
        }

        public static Entry of(String command, String description) {
            return new Entry(command, description, deriveSuggest(command));
        }
    }

    public static List<Component> format(String title, String subtitle, List<Entry> entries, String footer) {
        List<Component> lines = new ArrayList<>(entries.size() + 5);
        lines.add(RULE);
        lines.add(Component.text("✦ ", EMERALD, TextDecoration.BOLD)
                .append(Component.text(title, AMBER, TextDecoration.BOLD)));
        if (subtitle != null && !subtitle.isBlank()) {
            lines.add(Component.text(subtitle, NamedTextColor.GRAY));
        }
        for (Entry entry : entries) {
            Component hover = Component.text(entry.command(), SKY, TextDecoration.BOLD)
                    .append(Component.newline())
                    .append(Component.text(entry.description(), NamedTextColor.GRAY))
                    .append(Component.newline())
                    .append(Component.text("Clique para preencher no chat", EMERALD));
            Component line = Component.text("▸ ", AMBER)
                    .append(Component.text(entry.command(), SKY))
                    .append(Component.text(" — ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(entry.description(), NamedTextColor.GRAY))
                    .hoverEvent(HoverEvent.showText(hover))
                    .clickEvent(ClickEvent.suggestCommand(entry.suggest()));
            lines.add(line);
        }
        if (footer != null && !footer.isBlank()) {
            lines.add(Component.text(footer, NamedTextColor.DARK_GRAY, TextDecoration.ITALIC));
        }
        lines.add(RULE);
        return List.copyOf(lines);
    }

    public static void send(CommandSender sender, String title, String subtitle, List<Entry> entries, String footer) {
        for (Component line : format(title, subtitle, entries, footer)) {
            sender.sendMessage(line);
        }
    }

    public static boolean isHelpArg(String arg) {
        return arg != null && (arg.equalsIgnoreCase("help") || arg.equalsIgnoreCase("ajuda") || arg.equals("?"));
    }

    private static String deriveSuggest(String command) {
        int placeholder = command.indexOf('<');
        int optional = command.indexOf('[');
        int cut = placeholder >= 0 && optional >= 0
                ? Math.min(placeholder, optional)
                : Math.max(placeholder, optional);
        if (cut < 0) return command.trim();
        return command.substring(0, cut).trim() + " ";
    }
}
