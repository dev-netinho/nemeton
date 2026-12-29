package dev.nemeton.service;

import dev.nemeton.config.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.List;

public final class ExperienceService {
    private static final Duration LASCADO_COOLDOWN = Duration.ofMinutes(10);

    private final JavaPlugin plugin;
    private final Settings settings;
    private final NamespacedKey starterKitKey;
    private final NamespacedKey lascadoKitKey;

    public ExperienceService(JavaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        this.starterKitKey = new NamespacedKey(plugin, "starter_kit_claimed");
        this.lascadoKitKey = new NamespacedKey(plugin, "lascado_kit_claimed");
    }

    public void welcome(Player player) {
        hubLocation().ifPresent(player::setCompassTarget);
        player.showTitle(Title.title(Component.text("Nemeton"), Component.text("A árvore antiga protege a clareira.")));
        player.sendMessage("§6Bem-vindo ao §eNemeton§6.");
        player.sendMessage("§7Pegue §f/kit§7, leia §f/guia§7 e fale com os 5 moradores da clareira.");
        player.sendMessage("§7Use §f/santuario§7 (paz), §f/clan§7 e §f/cerco§7 (guerra), §f/mods itens§7 e §f/lapide§7.");
    }

    public void firstJoin(Player player) {
        hubLocation().ifPresent(location -> player.teleportAsync(location).thenRun(() ->
                Bukkit.getScheduler().runTask(plugin, () -> welcome(player))));
        giveGuide(player, true);
        claimStarterKit(player, true);
    }

    public void giveGuide(Player player, boolean quiet) {
        ItemStack guide = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) guide.getItemMeta();
        meta.title(Component.text("Guia do Nemeton"));
        meta.author(Component.text("Nemeton"));
        meta.addPages(
                Component.text("""
                        A Clareira (Hub)

                        A árvore antiga protege a clareira em X 1340 · Z 1460.

                        Aqui não há PvP, grife ou claim privado.

                        Converse com Eira, Mara, Borin, Tarin e Nara.
                        """),
                Component.text("""
                        Começo Rápido

                        /kit — kit inicial único
                        /kit lascado — cobre (10m)
                        /guia — este livro
                        /menu — painel geral
                        /mapa — mapa ao vivo
                        /nemeton — voltar ao Hub
                        /lapide — última morte
                        """),
                Component.text("""
                        Santuário (Paz)

                        /santuario marcar
                        /santuario expandir
                        /santuario confiar <nick>

                        Até 4 chunks conectados 100% impenetráveis: estranhos não entram, sem PvP e sem TNT.
                        """),
                Component.text("""
                        Clãs (Guerra)

                        /clan criar <nome> <tag>
                        /clan convidar <nick>
                        /clan claim
                        /clan cofre definir

                        Até 50 chunks conectados com PvP aberto 24/7 e alvo de Cerco.
                        """),
                Component.text("""
                        Cerco 24/7

                        Use Carga de Cerco a até 64 blocos de um Clã rival.

                        Alarme por DM no Discord -> 3m preparo -> 30m só explosões (Obsidiana = 5 TNTs).

                        Saque real de baús + 50% do Cofre -> 12h escudo.
                        """),
                Component.text("""
                        Nemeton+ (/mods)

                        Itens autorais sem modpack!

                        Minere minérios no Survival para achar Essência do Nemeton.

                        Carga de Cerco: 4 TNT + 4 Essências + 1 Olho do Fim.
                        Veja /mods itens.
                        """),
                Component.text("""
                        Trocas e Mochila

                        /troca <jogador>
                        Troca segura sem moeda virtual (/troca abrir ou cancelar).

                        Mochila: couro + linha + baú. Use /mochila (27 espaços).
                        """),
                Component.text("""
                        Discord e Regras

                        Sua conta vinculada recebe DMs urgentes de cerco, chat global e voz.

                        Comandos úteis:
                        /cerco status | ajuda
                        /mods | /mods itens

                        0% pay-to-win. Bom jogo!
                        """));
        guide.setItemMeta(meta);
        addOrDrop(player, guide);
        if (!quiet) player.sendMessage("§aGuia entregue.");
    }

    public void claimStarterKit(Player player) {
        claimStarterKit(player, false);
    }

    public void claimLascadoKit(Player player) {
        long now = System.currentTimeMillis();
        Long lastClaimed = player.getPersistentDataContainer().get(lascadoKitKey, PersistentDataType.LONG);
        if (lastClaimed != null) {
            long availableAt = lastClaimed + LASCADO_COOLDOWN.toMillis();
            if (now < availableAt) {
                player.sendMessage("§eO kit lascado fica disponível novamente em §f" + remaining(availableAt - now) + "§e.");
                return;
            }
        }
        player.getPersistentDataContainer().set(lascadoKitKey, PersistentDataType.LONG, now);
        giveLascadoKit(player);
        player.sendMessage("§aKit lascado entregue. Você pode pegar outro em 10 minutos.");
    }

    private void giveLascadoKit(Player player) {
        addOrDrop(player, named(Material.COMPASS, "§eBússola do Nemeton", "§7Aponte para o farol do mundo."));
        addOrDrop(player, named(Material.COPPER_SWORD, "§6Espada Lascada de Cobre", "§7Pra quem começa torto, mas começa equipado."));
        addOrDrop(player, named(Material.COPPER_PICKAXE, "§6Picareta Lascada de Cobre", "§7Mesma coragem do kit inicial, só que mais brilhosa."));
        addOrDrop(player, named(Material.COPPER_AXE, "§6Machado Lascado de Cobre", "§7Serve pra madeira e pra autoestima."));
        addOrDrop(player, new ItemStack(Material.BREAD, 16));
        addOrDrop(player, new ItemStack(Material.TORCH, 24));
        addOrDrop(player, new ItemStack(Material.OAK_SAPLING, 4));
        addOrDrop(player, named(Material.COPPER_BOOTS, "§6Botas Lascadas de Cobre", "§7Pra sair do Nemeton fazendo barulho."));
    }

    private String remaining(long millis) {
        long seconds = Math.max(1, (millis + 999) / 1000);
        long minutes = seconds / 60;
        long leftoverSeconds = seconds % 60;
        if (minutes <= 0) return leftoverSeconds + "s";
        if (leftoverSeconds == 0) return minutes + "min";
        return minutes + "min " + leftoverSeconds + "s";
    }

    private void claimStarterKit(Player player, boolean quiet) {
        if (player.getPersistentDataContainer().has(starterKitKey, PersistentDataType.BYTE)) {
            if (!quiet) player.sendMessage("§eVocê já pegou o kit inicial.");
            return;
        }
        player.getPersistentDataContainer().set(starterKitKey, PersistentDataType.BYTE, (byte) 1);
        addOrDrop(player, named(Material.COMPASS, "§eBússola do Nemeton", "§7Aponte para o farol do mundo."));
        addOrDrop(player, new ItemStack(Material.STONE_SWORD));
        addOrDrop(player, new ItemStack(Material.STONE_PICKAXE));
        addOrDrop(player, new ItemStack(Material.STONE_AXE));
        addOrDrop(player, new ItemStack(Material.BREAD, 16));
        addOrDrop(player, new ItemStack(Material.TORCH, 24));
        addOrDrop(player, new ItemStack(Material.OAK_SAPLING, 4));
        addOrDrop(player, new ItemStack(Material.LEATHER_BOOTS));
        if (!quiet) player.sendMessage("§aKit inicial entregue. Boa aventura.");
    }

    private ItemStack named(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        meta.lore(List.of(Component.text(lore)));
        item.setItemMeta(meta);
        return item;
    }

    private void addOrDrop(Player player, ItemStack item) {
        PlayerInventory inventory = player.getInventory();
        inventory.addItem(item).values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private java.util.Optional<Location> hubLocation() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return java.util.Optional.empty();
        return java.util.Optional.of(new Location(world, settings.hub().x(), settings.hub().y(), settings.hub().z(), settings.hub().yaw(), settings.hub().pitch()));
    }
}
