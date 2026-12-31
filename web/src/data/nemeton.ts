export type EditionId = "java" | "bedrock" | "horizon";
export type TutorialId = "despertar" | "santuario" | "mercado" | "cerco" | "bosses" | "coroa";

export interface EditionSpec {
  readonly id: EditionId;
  readonly ringLabel: string;
  readonly version: string;
  readonly address: string;
  readonly port?: string;
  readonly copyValue: string;
  readonly authNote: string;
  readonly accentHex: string;
}

export interface TutorialStepItem {
  readonly title: string;
  readonly detail: string;
}

export interface TutorialFactItem {
  readonly label: string;
  readonly value: string;
}

export interface TutorialGuideFigure {
  readonly name: string;
  readonly spot: readonly [number, number, number];
  readonly yawDeg: number;
  readonly headPortrait: string;
  readonly tunicHex: number;
  readonly hairHex: number;
}

export interface TutorialSpec {
  readonly id: TutorialId;
  readonly num: string;
  readonly shortLabel: string;
  readonly title: string;
  readonly subtitle: string;
  readonly accentHex: string;
  readonly summary: string;
  readonly inGameDemo: string;
  readonly steps: readonly TutorialStepItem[];
  readonly facts: readonly TutorialFactItem[];
  readonly commands: readonly string[];
  readonly landmarkSpot: readonly [number, number, number];
  readonly focusCamera: readonly [number, number, number];
  readonly focusTarget: readonly [number, number, number];
  readonly guideFigure?: TutorialGuideFigure;
}

export interface BossHighlight {
  readonly name: string;
  readonly drop: string;
  readonly relic: string;
  readonly ritual: string;
  readonly accentHex: string;
}

export interface SiegePhase {
  readonly step: string;
  readonly title: string;
  readonly detail: string;
}

export interface CommandItem {
  readonly command: string;
  readonly title: string;
  readonly description: string;
}

export interface CommandGroup {
  readonly id: string;
  readonly label: string;
  readonly items: readonly CommandItem[];
}

export const SERVER_INFO = {
  name: "NEMETON",
  javaAddress: "nemeton.olua.me",
  bedrockAddress: "nemeton.olua.me:443",
  bedrockHost: "nemeton.olua.me",
  bedrockPort: "443",
  bedrockAddUrl: "minecraft://?addExternalServer=Nemeton|nemeton.olua.me:443",
  mapUrl: "https://mapa-nemeton.olua.me/?world=minecraft_overworld&zoom=5&x=1340&z=1460",
  discordUrl: "https://discord.gg/GdsnyHGXw5",
  spawnCoords: "X 1340 · Y 72 · Z 1460",
  slots: "12 vagas",
  philosophy: "0% pay-to-win",
} as const;

export const EDITIONS: readonly EditionSpec[] = [
  {
    id: "java",
    ringLabel: "JAVA",
    version: "26.3 / 26.4.1",
    address: "nemeton.olua.me",
    copyValue: "nemeton.olua.me",
    authNote: "Protegido por /register e /login (AuthMe) + vínculo obrigatório no Discord.",
    accentHex: "#4ade80",
  },
  {
    id: "bedrock",
    ringLabel: "BEDROCK",
    version: "26.40–26.71",
    address: "nemeton.olua.me · porta 443",
    port: "443",
    copyValue: "nemeton.olua.me",
    authNote: "NetherNet HTTPS na porta 443, login automático sem senha via Floodgate/FloodPass e menus nativos.",
    accentHex: "#52e5ff",
  },
  {
    id: "horizon",
    ringLabel: "HORIZON",
    version: "Rust Edition",
    address: "nemeton.olua.me",
    copyValue: "nemeton.olua.me",
    authNote: "Conecta pelo endereço Java com /register, /login e total paridade visual.",
    accentHex: "#f09b4b",
  },
];

export const SIEGE_PHASES: readonly SiegePhase[] = [
  { step: "01", title: "Carga de Cerco", detail: "Ative a até 64 blocos do Clã rival (4 TNT + 4 Essências + 1 Olho do Fim)." },
  { step: "02", title: "DM Urgente", detail: "Líder e membros recebem alerta imediato no Discord com menção ao cargo." },
  { step: "03", title: "3 min Preparo", detail: "Defensores organizam a base e atacantes montam canhões de TNT." },
  { step: "04", title: "30 min Cerco", detail: "Obsidiana = 5 TNTs · Crying/Anchor = 6 TNTs · Saque de baús, 50% Cofre e Troféus." },
  { step: "05", title: "12h Escudo", detail: "Proteção automática pós-cerco e pontuação registrada na Coroa da Clareira." },
];

export const BOSS_HIGHLIGHTS: readonly BossHighlight[] = [
  {
    name: "Wither",
    drop: "Coração Abissal + Troféu Abissal",
    relic: "Machado do Guardião",
    ritual: "Invocação Vanilla tradicional",
    accentHex: "#ef4444",
  },
  {
    name: "Dragão do End",
    drop: "Coração do Fim + Troféu do Fim",
    relic: "Peitoral Sentinela",
    ritual: "Cristais do End no portal",
    accentHex: "#a872ff",
  },
  {
    name: "Elder Guardian (1.6× HP)",
    drop: "Olho das Marés + Troféu das Marés",
    relic: "Tridente das Marés",
    ritual: "Oferenda das Marés em altar 3×3 de Prismarino + Lanterna do Mar",
    accentHex: "#52e5ff",
  },
  {
    name: "Warden (1.25× HP)",
    drop: "Eco Profundo + Troféu do Eco",
    relic: "Botas do Eco Silencioso",
    ritual: "Oferenda do Eco em altar 3×3 de Sculk + Shrieker/Sensor",
    accentHex: "#4ade80",
  },
];

export const TUTORIALS: readonly TutorialSpec[] = [
  {
    id: "despertar",
    num: "01",
    shortLabel: "Primeiros Passos",
    title: "Chegada, Vínculo & /tutorial",
    subtitle: "Voo cinematográfico, 6 capítulos com Dioramas 3D e 8 marcos orgânicos",
    accentHex: "#4ade80",
    summary:
      "Ao entrar pela primeira vez, você vincula seu Discord, contempla o voo panorâmico de 15s pela Clareira e aprende jogando — sem BossBar fixa e sem itens grátis quebrando o survival.",
    inGameDemo: "/tutorial intro",
    steps: [
      {
        title: "Vincule o Discord (obrigatório)",
        detail: "No 1º acesso aparece um código de 4 dígitos. Envie por DM ao bot do Nemeton e reconecte para liberar entrada, voz por proximidade e alertas de cerco.",
      },
      {
        title: "Autentique-se na Clareira",
        detail: "No Java e Horizon use /register e /login. No Bedrock o login é automático via FloodPass sem pedir senha.",
      },
      {
        title: "Assista ao Voo ou abra o Caderno",
        detail: "O voo panorâmico de 15s roda suave com Shift para sair na hora. Quando quiser, use /tutorial (ou /jornada) para abrir os 6 capítulos e Dioramas 3D.",
      },
      {
        title: "Entre na Voz por Proximidade (sem modpack)",
        detail: "Com o Discord vinculado, entre no canal de voz 🌳 Lobby do Nemeton. Ao chegar a até 48 blocos horizontais (24 verticais) de outros jogadores no jogo, o bot cria e move vocês automaticamente para uma sala de voz privada — funciona em Java, Bedrock e Horizon.",
      },
      {
        title: "Evolua nos 8 Marcos Orgânicos",
        detail: "Toasts nativos (nemeton:tutorial/*) disparam apenas no momento real do jogo (sair dos portões, selar base, minerar Essência). Silencie quando quiser com /tutorial silenciar.",
      },
    ],
    facts: [
      { label: "Spawn seguro", value: "X 1340 · Y 72 · Z 1460" },
      { label: "Voz proximidade", value: "Discord 🌳 Lobby · 48 blocos (sem mod)" },
      { label: "Marcos no jogo", value: "8 Toasts (0 recompensas em itens)" },
      { label: "Checkpoints & TPA", value: "5 pontos iguais (0% P2W) · /ponto & /tpa" },
      { label: "Kits iniciais", value: "/kit (único) · /kit lascado (10m)" },
    ],
    commands: ["/tutorial", "/ponto", "/tpa <nick>", "/kit", "/guia", "/nemeton"],
    landmarkSpot: [0.5, 4.2, 11.5],
    focusCamera: [4.5, 9.5, 29.0],
    focusTarget: [-3.0, 6.0, 4.5],
    guideFigure: {
      name: "Eira",
      spot: [-13, 1, 21],
      yawDeg: -90,
      headPortrait: "/assets/npcs/eira-head.png",
      tunicHex: 0x3ba55c,
      hairHex: 0xc29855,
    },
  },
  {
    id: "santuario",
    num: "02",
    shortLabel: "Santuário & Enxada",
    title: "Santuário Bloco a Bloco",
    subtitle: "Base pessoal 100% impenetrável com Enxada de Demarcação e bordas em poeira",
    accentHex: "#52e5ff",
    summary:
      "Escolha exatamente cada bloco da sua casa sem ficar preso a chunks rígidos. O Santuário bloqueia até a entrada (ENTRY=DENY) de quem você não confiou — sem PvP, sem explosões e sem roubo.",
    inGameDemo: "/tutorial demo santuario",
    steps: [
      {
        title: "Esvazie a mão e pegue a Enxada",
        detail: "Deixe a mão principal vazia e execute /santuario marcar (ou expandir) para receber a Enxada de Demarcação temporária.",
      },
      {
        title: "Marque os dois cantos da área",
        detail: "Clique Esquerdo define Pos1 e Clique Direito define Pos2 (mínimo 5×5 por retângulo, áreas conectadas lateralmente até 1.024 blocos²).",
      },
      {
        title: "Confirme e visualize o perímetro",
        detail: "Use Shift + Clique Direito (ou /santuario confirmar) para selar. A borda em poeira leve liga sozinha e pode ser alternada com /santuario borda.",
      },
      {
        title: "Compartilhe só com quem confia",
        detail: "Use /santuario confiar <nick> para liberar entrada e construção. Estranhos são barrados automaticamente na fronteira.",
      },
    ],
    facts: [
      { label: "Área máxima", value: "1.024 blocos² conectados (mín. 5×5)" },
      { label: "Proteção", value: "ENTRY=DENY · Sem PvP · Sem TNT" },
      { label: "Enxada", value: "Temporária · 0 dano · não dropa" },
      { label: "Pós-morte", value: "Lápide privada protegida (/lapide)" },
    ],
    commands: ["/santuario marcar", "/santuario confirmar", "/santuario borda", "/santuario confiar <nick>", "/lapide"],
    landmarkSpot: [20.5, 1.2, 10.5],
    focusCamera: [6.5, 9.6, 17.5],
    focusTarget: [20.5, 3.8, 8.2],
    guideFigure: {
      name: "Tarin",
      spot: [20, 1, 10],
      yawDeg: 90,
      headPortrait: "/assets/npcs/tarin-head.png",
      tunicHex: 0x39a9c8,
      hairHex: 0x2e2724,
    },
  },
  {
    id: "mercado",
    num: "03",
    shortLabel: "Mercado Físico",
    title: "Mercado Offline & Trocas",
    subtitle: "100% Esmeraldas e Diamantes físicos — zero saldo inventado",
    accentHex: "#f5b349",
    summary:
      "Nenhuma moeda virtual ou loja infinita. Todo comércio do Nemeton gira em Esmeraldas e Diamantes minerados por jogadores, com compra e venda mesmo offline e troca presencial segura.",
    inGameDemo: "/tutorial demo mercado",
    steps: [
      {
        title: "Explore ofertas abertas",
        detail: "Execute /mercado para abrir o catálogo paginado (GUI 54 slots no Java/Horizon ou Form nativo no Bedrock) e comprar pagando em Esmeraldas ou Diamantes.",
      },
      {
        title: "Anuncie segurando o item",
        detail: "Segure o item na mão e use /mercado vender <preço> <esmeralda|diamante> para deixá-lo à venda mesmo quando você desconectar.",
      },
      {
        title: "Colete pagamentos offline",
        detail: "Ao logar você recebe aviso das vendas concluídas. Use /mercado coletar (com espaço livre no inventário) para sacar suas gemas ou devoluções.",
      },
      {
        title: "Prefere escambo direto?",
        detail: "Use /troca <nick> perto de outro jogador para abrir a mesa de troca segura com revisão e confirmação dupla.",
      },
    ],
    facts: [
      { label: "Moeda aceita", value: "Esmeraldas e Diamantes físicos" },
      { label: "Segurança", value: "Transações SQL atômicas anti-duping" },
      { label: "Crossplay", value: "GUI Java/Horizon + Forms Bedrock" },
      { label: "Coleta offline", value: "Entrega garantida via /mercado coletar" },
    ],
    commands: ["/mercado", "/mercado coletar", "/troca <nick>", "/tutorial demo mercado"],
    landmarkSpot: [13.5, 1.2, 21.5],
    focusCamera: [-2.5, 9.6, 25.5],
    focusTarget: [14.5, 4.0, 18.8],
    guideFigure: {
      name: "Mara",
      spot: [13, 1, 21],
      yawDeg: 90,
      headPortrait: "/assets/npcs/mara-head.png",
      tunicHex: 0xc9922c,
      hairHex: 0x4b2f24,
    },
  },
  {
    id: "cerco",
    num: "04",
    shortLabel: "Clãs & Cerco 24/7",
    title: "Clãs, Cerco TNT & Troféus",
    subtitle: "Territórios até 12.800 blocos², PvP aberto 24/7 e guerra real com canhões",
    accentHex: "#ef4444",
    summary:
      "Enquanto seu Santuário pessoal é intocável, o território de Clã é zona de guerra real: PvP 24/7, Cofre disputado, Troféus físicos roubáveis e Cerco com explosões cronometradas.",
    inGameDemo: "/tutorial demo cerco",
    steps: [
      {
        title: "Crie e demarque o território",
        detail: "Use /clan criar <nome> <tag> e demarque até 12.800 blocos² conectados com /clan claim (Enxada de mão vazia) + /clan borda para ver limites.",
      },
      {
        title: "Forje e ative a Carga de Cerco",
        detail: "Combine 4 TNT + 4 Essências + 1 Olho do Fim (/mods itens) e clique direito a até 64 blocos do Clã rival para iniciar o Cerco 24/7.",
      },
      {
        title: "DM urgente + 3 min de preparo",
        detail: "O Clã defensor recebe alerta urgente por DM no Discord. Durante 3 minutos, defensores blindam a base e atacantes armam canhões de TNT.",
      },
      {
        title: "30 min de brecha, saque e Troféus",
        detail: "Explosões quebram paredes (Obsidiana = 5 TNTs, Crying/Anchor = 6 TNTs) sem vaporizar baús. Invasores saqueiam baús, 50% do Cofre e roubam Troféus físicos expostos.",
      },
    ],
    facts: [
      { label: "Território Clã", value: "Até 12.800 blocos² · PvP 24/7" },
      { label: "Durabilidade TNT", value: "Obsidiana 5× · Crying/Anchor 6×" },
      { label: "Saque & Escudo", value: "Baús + 50% Cofre + Troféus · 12h escudo" },
      { label: "Simulação 3D", value: "Teste ao vivo com /tutorial demo cerco" },
    ],
    commands: ["/clan criar <nome> <tag>", "/clan claim", "/cerco ajuda", "/cerco status", "/tutorial demo cerco"],
    landmarkSpot: [-20.5, 1.2, 10.5],
    focusCamera: [-6.5, 9.6, 17.5],
    focusTarget: [-20.5, 3.8, 13.0],
    guideFigure: {
      name: "Borin",
      spot: [-20, 1, 10],
      yawDeg: -90,
      headPortrait: "/assets/npcs/borin-head.png",
      tunicHex: 0xb93838,
      hairHex: 0x3b271e,
    },
  },
  {
    id: "bosses",
    num: "05",
    shortLabel: "4 Bosses & Nemeton+",
    title: "Nemeton+, Relíquias & Rituais",
    subtitle: "Catálogo visual 3×3 sem modpack, 4 Grandes Bosses e 4 Troféus de Clã",
    accentHex: "#a872ff",
    summary:
      "Conteúdo autoral Vanilla+ sem precisar instalar nenhum mod. Minere Essências, enfrente 4 Grandes Bosses (com rituais de re-invocação 100% survival) e forje Relíquias e Troféus.",
    inGameDemo: "/tutorial demo bosses",
    steps: [
      {
        title: "Abra a grade visual 3×3",
        detail: "Execute /mods itens para abrir o catálogo visual onde cada item mostra exatamente a receita montada na bancada 3×3 (e Forms limpos no Bedrock).",
      },
      {
        title: "Minere Essências do Nemeton",
        detail: "Minérios raros têm chance de dropar Essência do Nemeton — ingrediente-base para Lâmina, Mochila 27 slots, Carga de Cerco e Oferendas.",
      },
      {
        title: "Derrote os 4 Grandes Bosses",
        detail: "Wither, Dragão do End, Elder Guardian (1.6× HP) e Warden (1.25× HP) dropam núcleos de Relíquias, anunciam no Discord e pontuam na Coroa.",
      },
      {
        title: "Re-invoque e exiba Troféus",
        detail: "Construa altares 3×3 com Oferenda das Marés ou Oferenda do Eco para re-invocar Elder Guardian e Warden. Coloque os 4 Troféus na base do Clã para pontuar a cada hora.",
      },
    ],
    facts: [
      { label: "Modpack", value: "Zero modpack · 100% server-side" },
      { label: "Relíquias", value: "5 relíquias Vanilla-safe Java/Bedrock" },
      { label: "Rituais", value: "Oferenda das Marés · Oferenda do Eco" },
      { label: "Troféus de Clã", value: "Pontuação horária · roubáveis em Cerco" },
    ],
    commands: ["/mods itens", "/mods", "/mochila", "/tutorial demo bosses"],
    landmarkSpot: [18.5, 1.2, -15.5],
    focusCamera: [12.5, 10.5, 2.0],
    focusTarget: [15.5, 4.2, -16.5],
    guideFigure: {
      name: "Nara",
      spot: [18, 1, -16],
      yawDeg: 0,
      headPortrait: "/assets/npcs/nara-head.png",
      tunicHex: 0x7d4cc4,
      hairHex: 0x5c3778,
    },
  },
  {
    id: "coroa",
    num: "06",
    shortLabel: "Coroa & Apoiador",
    title: "Coroa da Clareira & Apoiador",
    subtitle: "Temporada mensal de Clãs, Supply Drops diários e cosméticos 0% Pay-to-Win",
    accentHex: "#facc15",
    summary:
      "Disputa competitiva contínua para Clãs com monumento na Clareira, combinada a um pacote de Apoiador estritamente cosmético e de conforto seguro — zero vantagem de combate.",
    inGameDemo: "/tutorial demo coroa",
    steps: [
      {
        title: "Dispute a Escada Diária, Semanal e Mensal",
        detail: "Supply Drops caem diariamente (14h / 20h / 23h), o Boss da Semana dá bônus e Troféus pontuam todo ciclo no placar mensal /coroa.",
      },
      {
        title: "Conquiste Estátuas na Clareira",
        detail: "Ao fechar o mês, o Clã #1 em /coroa recebe o título Campeão do Mês e estátuas dedicadas no Monumento da praça Sul-Oeste.",
      },
      {
        title: "Conheça os 6 benefícios 0% P2W",
        detail: "Apoiadores (/apoiador) recebem cargo Discord + cor/gradiente RGB + título pré-aprovado, /fly seguro só na Clareira e próprio Santuário (com anti-queda), partículas/cor da borda, /hat + /armorstand, /craft /loom /stonecutter fora de combate e nome no Mural.",
      },
      {
        title: "Visualize o preview ao vivo",
        detail: "Dentro do jogo, /tutorial demo coroa exibe um preview em tempo real do anel de poeira colorida ao seu redor antes de qualquer escolha.",
      },
    ],
    facts: [
      { label: "Supply Drops", value: "Diários às 14:00, 20:00 e 23:00" },
      { label: "Voo Apoiador", value: "/fly só na Clareira e próprio Santuário" },
      { label: "Bancadas", value: "/craft · /loom · /stonecutter (sem /ec)" },
      { label: "Mural & Coroa", value: "Praça Sul da Clareira · /coroa no Discord" },
    ],
    commands: ["/coroa", "/apoiador", "/fly", "/hat", "/armorstand", "/tutorial demo coroa"],
    landmarkSpot: [-3.5, 1.5, 25.5],
    focusCamera: [11.5, 10.8, 10.0],
    focusTarget: [1.5, 3.6, 25.5],
  },
];

export const COMMAND_GROUPS: readonly CommandGroup[] = [
  {
    id: "primeiros",
    label: "Primeiros passos",
    items: [
      { command: "/tutorial", title: "Jornada do Nemeton", description: "Abre o Caderno de 6 Capítulos com Dioramas 3D animados (Java GUI e Bedrock Form)." },
      { command: "/tutorial intro", title: "Voo da Clareira", description: "Re-assiste ao voo cinematográfico de 15s pela Árvore Ancestral e Portões." },
      { command: "/tutorial silenciar", title: "Silenciar dicas", description: "Liga ou desliga as linhas de dica orgânica dos 8 marcos no survival." },
      { command: "/guia", title: "Livro do Nemeton", description: "Entrega novamente o guia completo escrito com todas as mecânicas." },
      { command: "/menu", title: "Painel rápido", description: "Menu unificado de atalhos para Bedrock, Java e Horizon." },
      { command: "/kit", title: "Kit inicial", description: "Ferramentas, comida e tochas (use /kit lascado de cobre a cada 10 min)." },
      { command: "/nemeton", title: "Voltar à Clareira", description: "Retorno seguro ao spawn em X 1340 · Y 72 · Z 1460 (bloqueado em combate)." },
      { command: "/ponto", title: "Checkpoints (até 5 iguais)", description: "Abre GUI 27 slots (Java/Horizon) ou Form nativo (Bedrock) para até 5 pontos no Overworld, Nether e The End (0% P2W; aliases /home e /checkpoint)." },
      { command: "/ponto marcar <nome>", title: "Marcar checkpoint", description: "Salva sua posição atual (ou /sethome [nome] e /delhome <nome>; warmup 3s parado e cooldown 60s)." },
      { command: "/tpa <nick>", title: "Teleporte entre jogadores", description: "Pede para ir até outro jogador (também /tpahere, /tpaccept e /tpadeny — expira em 60s, bloqueado em combate, Cerco/Raid e territórios alheios)." },
      { command: "/mapa", title: "Mapa em tempo real", description: "Exibe o link direto do squaremap centralizado na Clareira." },
    ],
  },
  {
    id: "santuario",
    label: "Santuário",
    items: [
      { command: "/santuario marcar", title: "Enxada de Demarcação", description: "Com a mão vazia, entrega a Enxada temporária para selecionar Pos1 e Pos2 bloco a bloco." },
      { command: "/santuario expandir", title: "Expandir área", description: "Adiciona novo retângulo conectado lateralmente até 1.024 blocos²." },
      { command: "/santuario confirmar", title: "Selar proteção", description: "Confirma a seleção com ENTRY=DENY (sem entrada, sem PvP e sem TNT)." },
      { command: "/santuario borda", title: "Bordas em poeira", description: "Alterna a visualização leve do perímetro externo real do seu Santuário." },
      { command: "/santuario confiar <nick>", title: "Conceder acesso", description: "Libera entrada e construção para amigos confiáveis (revogue com desconfiar)." },
      { command: "/lapide", title: "Última morte", description: "Aponta o barril privado da sua lápide protegida ao morrer." },
    ],
  },
  {
    id: "mercado",
    label: "Mercado & Nemeton+",
    items: [
      { command: "/mercado", title: "Mercado Offline da Mara", description: "Compra e venda offline 100% em Esmeraldas e Diamantes físicos." },
      { command: "/mercado coletar", title: "Sacar vendas", description: "Coleta Esmeraldas, Diamantes ou devoluções de vendas concluídas offline." },
      { command: "/troca <nick>", title: "Troca presencial", description: "Escambo direto com revisão e confirmação dupla entre dois jogadores." },
      { command: "/mods itens", title: "Catálogo visual 3×3", description: "Mostra todas as Relíquias, Rituais, Carga de Cerco e receitas 3×3 montadas." },
      { command: "/mods restaurar", title: "Restaurar visual", description: "Atualiza itens antigos do Nemeton+ para o formato atual Vanilla-safe." },
      { command: "/mochila", title: "Mochila 27 slots", description: "Abre a mochila portátil forjada com Essências do Nemeton." },
    ],
  },
  {
    id: "clans",
    label: "Clãs & Cerco 24/7",
    items: [
      { command: "/clan criar <nome> <tag>", title: "Fundar clã", description: "Cria clã, tag e canais dedicados com PvP aberto 24/7 em território." },
      { command: "/clan claim", title: "Demarcar território", description: "Com a mão vazia, entrega a Enxada para proteger até 12.800 blocos² conectados." },
      { command: "/clan borda", title: "Perímetro do clã", description: "Mostra as fronteiras externas do território do clã em poeira leve." },
      { command: "/clan cofre definir", title: "Definir cofre", description: "Marca o baú central do clã (50% saqueável durante Cerco ativo)." },
      { command: "/cerco status", title: "Status de cerco", description: "Exibe cercos ativos, tempo restante ou escudo de 12h do seu clã." },
      { command: "/cerco ajuda", title: "Regras do Cerco 24/7", description: "Resume Carga de Cerco, DM Discord, 3m preparo, 30m TNT e roubo de Troféus." },
      { command: "/coroa", title: "Coroa da Clareira", description: "Ranking mensal dos clãs, Boss em destaque da semana e Troféus ativos." },
    ],
  },
  {
    id: "apoiador",
    label: "Apoiador (0% P2W)",
    items: [
      { command: "/apoiador", title: "Painel cosmético", description: "Personalize cor/gradiente de nick, título pré-aprovado, partículas e cor da borda." },
      { command: "/fly", title: "Voo seguro", description: "Ativa voo exclusivamente na Clareira e no próprio Santuário (com anti-queda)." },
      { command: "/hat", title: "Chapéu cosmético", description: "Equipa blocos/itens válidos na cabeça com proteção contra Curse of Binding." },
      { command: "/armorstand", title: "Poses de Suporte", description: "Edita poses de Suportes de Armadura no seu Santuário ou Clã acessível." },
      { command: "/craft", title: "Bancadas portáteis", description: "Abre bancada fora de combate/cerco (também /loom e /stonecutter — sem /enderchest)." },
      { command: "/apoiador mensagem <texto>", title: "Flair de território", description: "Define mensagem sanitizada exibida na entrada do seu Santuário ou Clã." },
    ],
  },
  {
    id: "discord",
    label: "Discord",
    items: [
      { command: "🌳 Lobby do Nemeton", title: "Voz por proximidade (sem modpack)", description: "Entre nesse canal de voz no Discord com a conta vinculada: ao ficar a até 48 blocos (24 verticais) de outros jogadores, o bot move vocês para uma sala dinâmica e devolve ao Lobby acima de 56 blocos (Java, Bedrock e Horizon)." },
      { command: "/coroa", title: "Placar no Discord", description: "Consulta a liderança mensal da Coroa da Clareira direto no chat do Discord." },
      { command: "/clan status", title: "Resumo do clã", description: "Mostra membros, território, cofre e escudo do clã sem abrir o jogo." },
      { command: "/clan recrutar @pessoa", title: "Recrutar membro", description: "Envia convite oficial pelo Discord (confirmado no jogo com /clan aceitar)." },
      { command: "/online", title: "Jogadores online", description: "Lista quem está conectado no Nemeton no momento." },
    ],
  },
];
