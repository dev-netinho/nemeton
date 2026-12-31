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
    private TutorialService tutorial;

    public ExperienceService(JavaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        this.starterKitKey = new NamespacedKey(plugin, "starter_kit_claimed");
        this.lascadoKitKey = new NamespacedKey(plugin, "lascado_kit_claimed");
    }

    public void setTutorialService(TutorialService tutorial) {
        this.tutorial = tutorial;
    }

    public void welcome(Player player) {
        hubLocation().ifPresent(player::setCompassTarget);
        player.showTitle(Title.title(Component.text("Nemeton"), Component.text("A árvore antiga protege a clareira.")));
        player.sendMessage("§6Bem-vindo ao §eNemeton§6.");
        player.sendMessage("§7Use §a/tutorial §7para Capítulos & Dioramas 3D, §f/kit§7 e §f/guia§7.");
        player.sendMessage("§7Atalhos: §f/ponto§7, §f/tpa§7, §f/santuario§7, §f/clan§7, §f/cerco§7, §f/mercado§7, §f/coroa§7, §f/apoiador§7 e §f/mods itens§7.");
    }

    public void firstJoin(Player player) {
        hubLocation().ifPresent(location -> player.teleportAsync(location).thenRun(() ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    hubLocation().ifPresent(player::setCompassTarget);
                    if (tutorial != null) {
                        tutorial.queueFirstJoinIntro(player);
                    } else {
                        welcome(player);
                    }
                })));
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
                        Checkpoints & TPA

                        /ponto (ou /home) — GUI com até 5 pontos iguais para todos (0% P2W) no Overworld, Nether e End.

                        /sethome [nome] · /delhome
                        /tpa <nick> · /tpahere
                        /tpaccept · /tpadeny

                        Warmup 3s parado · 60s cd. Bloqueado em combate, Cerco/Raid e terreno alheio.
                        """),
                Component.text("""
                        Santuário (Paz)

                        Com a mão vazia:
                        /santuario marcar
                        Recebe Enxada de Demarcação: marque Pos1 e Pos2 (até 1.024 blocos²).

                        /santuario borda — vê a borda em poeira
                        /santuario confiar <nick>
                        """),
                Component.text("""
                        Clãs (Guerra)

                        /clan criar <nome> <tag>
                        /clan convidar <nick>
                        /clan claim (mão vazia -> Enxada)
                        /clan borda — poeira de borda
                        /clan cofre definir

                        Até 12.800 blocos² com PvP 24/7 e Cerco.
                        """),
                Component.text("""
                        Cerco 24/7 e Troféus

                        Use Carga de Cerco a até 64 blocos de um Clã rival.

                        DM Discord -> 3m preparo -> 30m explosões (Obsidiana = 5 TNTs).

                        Saque baús, 50% do Cofre e ROUBE Troféus de Boss expostos!
                        Escudo pós-cerco: 12h.
                        """),
                Component.text("""
                        4 Bosses & Rituais

                        Wither, Dragão, Elder Guardian e Warden dropam Relíquias e Troféus de Clã.

                        Re-invoque Elder Guardian (Oferenda das Marés) e Warden (Oferenda do Eco).

                        Veja a grade 3x3 visual em /mods itens!
                        """),
                Component.text("""
                        Mercado da Mara

                        /mercado (ou fale com Mara) — loja offline 100% em Esmeraldas e Diamantes físicos!

                        /mercado vender <preço> <moeda>
                        /mercado coletar

                        /troca <nick> para troca presencial.
                        """),
                Component.text("""
                        Coroa & Supply Drops

                        Supply Drops diários caem no mundo aberto com loot disputável.

                        /coroa mostra o ranking mensal dos Clãs (Troféus, Bosses, Cercos e Defesas).

                        O Clã #1 ganha estátuas na Clareira e título Campeão do Mês!
                        """),
                Component.text("""
                        Apoiador (0% P2W)

                        /apoiador — cosméticos e conforto seguro:

                        • Cargo ✨ Apoiador, cor/gradiente de nick e título
                        • /fly na Clareira e próprio Santuário (anti-queda)
                        • Partículas (off em PvP/Cerco), /hat e /armorstand
                        • /craft, /loom, /stonecutter
                        • Mural na Clareira e flair de território
                        """),
                Component.text("""
                        Discord e Mochila

                        Conta vinculada recebe DMs de cerco, voz e /coroa no Discord.

                        Mochila: couro + linha + baú (/mochila, 27 slots).

                        0% pay-to-win, zero moeda virtual. Bom jogo!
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
