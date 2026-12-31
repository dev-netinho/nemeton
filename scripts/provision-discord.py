#!/usr/bin/env python3
"""Build the Nemeton Discord as an idempotent community hub."""

from __future__ import annotations

import argparse
import base64
import json
import mimetypes
import os
import pathlib
import re
import sys
import time
import urllib.error
import urllib.request

API = "https://discord.com/api/v10"
MARKER = "NEMETON_SETUP_V2"

ADMINISTRATOR = 1 << 3
VIEW_CHANNEL = 1 << 10
SEND_MESSAGES = 1 << 11
READ_MESSAGE_HISTORY = 1 << 16
ADD_REACTIONS = 1 << 6
CONNECT = 1 << 20
SPEAK = 1 << 21
USE_APPLICATION_COMMANDS = 1 << 31
CREATE_PUBLIC_THREADS = 1 << 35
CREATE_PRIVATE_THREADS = 1 << 36
SEND_MESSAGES_IN_THREADS = 1 << 38
THREAD_PERMISSIONS = CREATE_PUBLIC_THREADS | CREATE_PRIVATE_THREADS | SEND_MESSAGES_IN_THREADS


def request(token: str, method: str, path: str, body: object | None = None) -> object:
    payload = None if body is None else json.dumps(body).encode()
    headers = {"Authorization": f"Bot {token}", "User-Agent": "Nemeton/2.0"}
    if payload is not None:
        headers["Content-Type"] = "application/json"
    for attempt in range(5):
        req = urllib.request.Request(API + path, data=payload, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=25) as response:
                raw = response.read()
                return None if not raw else json.loads(raw)
        except urllib.error.HTTPError as error:
            detail = error.read().decode(errors="replace")
            if error.code == 429 and attempt < 4:
                try:
                    wait = float(json.loads(detail).get("retry_after", 1))
                except (ValueError, TypeError, json.JSONDecodeError):
                    wait = 1
                time.sleep(min(wait + 0.35, 60))
                continue
            raise RuntimeError(f"Discord {method} {path} respondeu {error.code}: {detail}") from error
    raise RuntimeError(f"Discord {method} {path} excedeu o limite de tentativas")


def overwrite(target_id: str, allow: int = 0, deny: int = 0, target_type: int = 0) -> dict:
    return {"id": target_id, "type": target_type, "allow": str(allow), "deny": str(deny)}


def bot_access(bot_id: str, voice: bool = False) -> dict:
    allow = VIEW_CHANNEL | READ_MESSAGE_HISTORY | SEND_MESSAGES | ADD_REACTIONS | USE_APPLICATION_COMMANDS
    if voice:
        allow |= CONNECT | SPEAK
    return overwrite(bot_id, allow=allow, target_type=1)


def find_or_create_role(token: str, guild_id: str, name: str, color: int,
                        aliases: tuple[str, ...] = (), hoist: bool = False) -> dict:
    roles = request(token, "GET", f"/guilds/{guild_id}/roles")
    existing = next((role for role in roles if role["name"] in (name, *aliases)), None)
    body = {"name": name, "color": color, "hoist": hoist, "mentionable": False}
    if existing:
        return request(token, "PATCH", f"/guilds/{guild_id}/roles/{existing['id']}", body)
    return request(token, "POST", f"/guilds/{guild_id}/roles", body)


def find_or_create_channel(token: str, guild_id: str, name: str, channel_type: int,
                           aliases: tuple[str, ...] = (), parent_id: str | None = None,
                           permissions: list[dict] | None = None, topic: str | None = None,
                           position: int | None = None) -> dict:
    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    existing = next((channel for channel in channels
                     if channel["name"] == name and channel["type"] == channel_type), None)
    if existing is None:
        existing = next((channel for channel in channels
                         if channel["name"] in aliases and channel["type"] == channel_type), None)
    body: dict[str, object] = {"name": name, "type": channel_type}
    if parent_id is not None:
        body["parent_id"] = parent_id
    if permissions is not None:
        body["permission_overwrites"] = permissions
    if topic is not None and channel_type == 0:
        body["topic"] = topic
    if position is not None:
        body["position"] = position
    if existing:
        return request(token, "PATCH", f"/channels/{existing['id']}", body)
    return request(token, "POST", f"/guilds/{guild_id}/channels", body)


def post_once(token: str, channel_id: str, key: str, embeds: list[dict], content: str = "") -> None:
    recent = request(token, "GET", f"/channels/{channel_id}/messages?limit=50")
    marker = f"{MARKER}:{key}"
    for embed_item in embeds:
        embed_item["footer"] = {"text": marker}
    body: dict[str, object] = {"embeds": embeds, "allowed_mentions": {"parse": []}}
    if content:
        body["content"] = content
    existing = next((message for message in recent
                     if any(embed_item.get("footer", {}).get("text") == marker for embed_item in message.get("embeds", []))), None)
    if existing:
        request(token, "PATCH", f"/channels/{channel_id}/messages/{existing['id']}", body)
        return
    request(token, "POST", f"/channels/{channel_id}/messages", body)


def embed(title: str, description: str, color: int, fields: list[tuple[str, str, bool]] = (),
          image: str | None = None) -> dict:
    result: dict[str, object] = {
        "title": title,
        "description": description,
        "color": color,
        "fields": [{"name": name, "value": value, "inline": inline} for name, value, inline in fields],
    }
    if image:
        result["image"] = {"url": image}
    return result


def upsert_env(path: pathlib.Path, key: str, value: str) -> None:
    text = path.read_text()
    pattern = rf"(?m)^{re.escape(key)}=.*$"
    line = f"{key}={value}"
    text = re.sub(pattern, lambda _: line, text) if re.search(pattern, text) else text.rstrip() + "\n" + line + "\n"
    path.write_text(text)


def replace(path: pathlib.Path, pattern: str, replacement: str) -> None:
    text = path.read_text()
    updated, count = re.subn(pattern, lambda _: replacement, text, flags=re.MULTILINE)
    if count != 1:
        raise RuntimeError(f"Esperava uma ocorrência de {pattern!r} em {path}, encontrei {count}")
    path.write_text(updated)


def upsert_yaml_key(path: pathlib.Path, section: str, key: str, value: str) -> None:
    text = path.read_text()
    key_pattern = rf"(?m)^  {re.escape(key)}:.*$"
    section_match = re.search(rf"(?m)^{re.escape(section)}:\s*$", text)
    if not section_match:
        raise RuntimeError(f"Seção {section!r} ausente em {path}")
    next_section = re.search(r"(?m)^\S[^\n]*:\s*$", text[section_match.end():])
    end = section_match.end() + (next_section.start() if next_section else len(text[section_match.end():]))
    block = text[section_match.start():end]
    line = f"  {key}: {value}"
    if re.search(key_pattern, block):
        block = re.sub(key_pattern, lambda _: line, block)
    else:
        block = block.rstrip() + "\n" + line + "\n\n"
    path.write_text(text[:section_match.start()] + block + text[end:])


def apply_server_config(root: pathlib.Path, result: dict, invite_url: str) -> None:
    env = root / ".env"
    core = root / "data/minecraft/plugins/NemetonCore/config.yml"
    discord = root / "data/minecraft/plugins/DiscordSRV/config.yml"
    linking = root / "data/minecraft/plugins/DiscordSRV/linking.yml"
    voice = root / "data/minecraft/plugins/DiscordSRV/voice.yml"

    upsert_env(env, "DISCORD_GUILD_ID", result["guild_id"])
    values = {
        "enabled": "true",
        "guild-id": repr(result["guild_id"]),
        "bot-token": repr(os.environ["DISCORD_BOT_TOKEN"]),
        "clans-category-id": repr(result["clans_category_id"]),
        "alerts-channel-id": repr(result["alerts_channel_id"]),
        "approved-role-id": repr(result["approved_role_id"]),
        "clan-leader-role-id": repr(result["clan_leader_role_id"]),
        "clan-officer-role-id": repr(result["clan_officer_role_id"]),
        "clan-member-role-id": repr(result["clan_member_role_id"]),
        "supporter-role-id": repr(result["supporter_role_id"]),
        "leaders-channel-id": repr(result["leaders_channel_id"]),
        "recruitment-channel-id": repr(result["recruitment_channel_id"]),
        "suggestions-channel-id": repr(result["suggestions_channel_id"]),
        "dm-log-channel-id": repr(result["dm_log_channel_id"]),
        "bot-user-id": repr(result["bot_user_id"]),
    }
    for key, value in values.items():
        upsert_yaml_key(core, "discord", key, value)
    upsert_yaml_key(core, "war", "raids-enabled", "true")

    replace(discord, r"^Channels:.*$", "Channels: " + json.dumps({"global": result["global_chat_channel_id"]}))
    replace(discord, r"^DiscordConsoleChannelId:.*$", 'DiscordConsoleChannelId: ""')
    replace(discord, r"^DiscordInviteLink:.*$", "DiscordInviteLink: " + json.dumps(invite_url))
    replace(discord, r"^DiscordChatChannelConsoleCommandEnabled:.*$", "DiscordChatChannelConsoleCommandEnabled: false")
    replace(discord, r"^Experiment_WebhookChatMessageDelivery:.*$", "Experiment_WebhookChatMessageDelivery: true")
    replace(discord, r"^MinecraftDiscordAccountLinkedRoleNameToAddUserTo:.*$",
            'MinecraftDiscordAccountLinkedRoleNameToAddUserTo: "🔗 Vinculado"')

    replace(linking, r"^  Enabled:.*$", "  Enabled: true")
    replace(linking, r"^  Bypass names:.*$", "  Bypass names: [oLuaLascado]")
    replace(linking, r"^  Must be in Discord server:.*$", f"  Must be in Discord server: {result['guild_id']}")
    replace(linking, r"^  Not linked message:.*$",
            '  Not linked message: "&eVincule seu &9Discord &epara jogar no Nemeton.\\n\\n&7Entre no Discord e envie uma DM para &b{BOT}&7 contendo apenas o código &b{CODE}&7.\\n\\n&7Convite » &b{INVITE}"')
    replace(linking, r"^    Require subscriber role to join:.*$", "    Require subscriber role to join: false")
    replace(linking, r"^    Subscriber roles:.*$", "    Subscriber roles: []")
    replace(linking, r"^    Require all of the listed roles:.*$", "    Require all of the listed roles: false")
    replace(linking, r"^    Kick message:.*$",
            '    Kick message: "&cEntre no Discord do Nemeton e vincule sua conta para jogar."')
    replace(linking, r"^    Not in server:.*$",
            '    Not in server: "&cVocê precisa estar no Discord do Nemeton para jogar.\\n\\nEntre em {INVITE}"')

    replace(voice, r"^Voice enabled:.*$", "Voice enabled: true")
    replace(voice, r"^Voice category:.*$", f"Voice category: {result['voice_category_id']}")
    replace(voice, r"^Lobby channel:.*$", f"Lobby channel: {result['voice_lobby_id']}")
    replace(voice, r"^Mute users who bypass speak permissions in the lobby:.*$",
            "Mute users who bypass speak permissions in the lobby: false")
    replace(voice, r"^  Vertical Strength:.*$", "  Vertical Strength: 24")
    replace(voice, r"^  Horizontal Strength:.*$", "  Horizontal Strength: 48")
    replace(voice, r"^  Falloff:.*$", "  Falloff: 8")

    output = root / "discord-provision.json"
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    os.chmod(env, 0o600)
    os.chmod(core, 0o600)
    os.chmod(discord, 0o600)
    os.chmod(output, 0o600)


def set_identity(token: str, guild_id: str, root: pathlib.Path | None) -> None:
    body: dict[str, object] = {"name": "Nemeton • Survival Comunitário"}
    if root:
        image = root / "assets/discord/nemeton-emblem.png"
        if image.exists():
            mime = mimetypes.guess_type(image.name)[0] or "image/png"
            body["icon"] = f"data:{mime};base64," + base64.b64encode(image.read_bytes()).decode()
    request(token, "PATCH", f"/guilds/{guild_id}", body)


def cleanup_defaults(token: str, guild_id: str, keep: set[str]) -> None:
    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    for channel in channels:
        if channel["id"] in keep or channel["name"] not in {"geral", "Geral"}:
            continue
        if channel["type"] == 0 and request(token, "GET", f"/channels/{channel['id']}/messages?limit=1"):
            continue
        try:
            request(token, "DELETE", f"/channels/{channel['id']}")
        except RuntimeError:
            pass
    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    for channel in channels:
        if channel["id"] in keep or channel["type"] != 4 or channel["name"] not in {"Canais de Texto", "Canais de Voz"}:
            continue
        if not any(child.get("parent_id") == channel["id"] for child in channels):
            try:
                request(token, "DELETE", f"/channels/{channel['id']}")
            except RuntimeError:
                pass


def cleanup_legacy(token: str, guild_id: str, keep: set[str], general_id: str,
                   approved_permissions: list[dict]) -> None:
    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    for channel in channels:
        if channel["id"] in keep or channel["type"] != 0:
            continue
        if channel["name"] in {"chat-global", "recrutamento", "comandos"}:
            messages = request(token, "GET", f"/channels/{channel['id']}/messages?limit=1")
            if not messages:
                request(token, "DELETE", f"/channels/{channel['id']}")
        elif channel["name"] == "geral":
            request(token, "PATCH", f"/channels/{channel['id']}", {
                "name": "☕・conversa-livre",
                "parent_id": general_id,
                "topic": "Conversa da comunidade que não precisa aparecer dentro do Minecraft.",
                "permission_overwrites": approved_permissions,
            })

    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    for category in channels:
        if category["id"] in keep or category["type"] != 4:
            continue
        if category["name"] not in {"CLÃS", "VOZ POR PROXIMIDADE", "Canais de Texto", "Canais de Voz"}:
            continue
        if not any(child.get("parent_id") == category["id"] for child in channels):
            request(token, "DELETE", f"/channels/{category['id']}")


def harden_channel_permissions(token: str, guild_id: str, clans_category_id: str) -> None:
    """Disable ad-hoc threads everywhere and keep old clan rooms private."""
    channels = request(token, "GET", f"/guilds/{guild_id}/channels")
    for channel in channels:
        deny = 0
        if channel["type"] in {0, 5}:
            deny |= THREAD_PERMISSIONS
        if channel.get("parent_id") == clans_category_id:
            if channel["type"] in {0, 5}:
                deny |= VIEW_CHANNEL
            elif channel["type"] == 2:
                deny |= VIEW_CHANNEL | CONNECT
        if not deny:
            continue
        current = next((item for item in channel.get("permission_overwrites", [])
                        if item["id"] == guild_id and item["type"] == 0), None)
        allow_value = int(current.get("allow", "0")) if current else 0
        deny_value = int(current.get("deny", "0")) if current else 0
        request(token, "PUT", f"/channels/{channel['id']}/permissions/{guild_id}", {
            "type": 0,
            "allow": str(allow_value & ~deny),
            "deny": str(deny_value | deny),
        })


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=pathlib.Path, help="Raiz local/remota do projeto Nemeton")
    args = parser.parse_args()
    root = args.root.resolve() if args.root else None
    token = os.environ.get("DISCORD_BOT_TOKEN", "").strip()
    if not token:
        raise SystemExit("DISCORD_BOT_TOKEN ausente")

    bot = request(token, "GET", "/users/@me")
    guilds = request(token, "GET", "/users/@me/guilds")
    requested = os.environ.get("DISCORD_GUILD_ID", "").strip()
    guild = next((item for item in guilds if item["id"] == requested), None) if requested else (guilds[0] if len(guilds) == 1 else None)
    if guild is None:
        raise SystemExit("O bot não encontrou o servidor Discord configurado")
    guild_id = guild["id"]
    administrator = bool(int(guild.get("permissions", "0")) & ADMINISTRATOR)

    guild_info = request(token, "GET", f"/guilds/{guild_id}")
    if administrator:
        set_identity(token, guild_id, root)
    approved = find_or_create_role(token, guild_id, "🌿 Aprovado", 0x65B891, ("Aprovado",), True)
    linked = find_or_create_role(token, guild_id, "🔗 Vinculado", 0x8F7BD8, ("Vinculado",))
    leader = find_or_create_role(token, guild_id, "👑 Líder de Clã", 0xF1C75B, hoist=True)
    officer = find_or_create_role(token, guild_id, "⚔️ Vice-Líder", 0xE87A5D, hoist=True)
    member = find_or_create_role(token, guild_id, "🛡️ Membro de Clã", 0x4D91C6)
    supporter = find_or_create_role(token, guild_id, "✨ Apoiador", 0xF5B349, ("Apoiador",), hoist=True)

    public_read = [overwrite(guild_id, VIEW_CHANNEL | READ_MESSAGE_HISTORY, THREAD_PERMISSIONS), bot_access(bot["id"])]
    public_read_only = [overwrite(guild_id, VIEW_CHANNEL | READ_MESSAGE_HISTORY, SEND_MESSAGES | THREAD_PERMISSIONS), bot_access(bot["id"])]
    approved_only = [
        overwrite(guild_id, deny=VIEW_CHANNEL | THREAD_PERMISSIONS),
        overwrite(approved["id"], VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY | ADD_REACTIONS | USE_APPLICATION_COMMANDS),
        overwrite(linked["id"], VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY | ADD_REACTIONS | USE_APPLICATION_COMMANDS),
        bot_access(bot["id"]),
    ]
    approved_read_only = [
        overwrite(guild_id, VIEW_CHANNEL | READ_MESSAGE_HISTORY, SEND_MESSAGES | THREAD_PERMISSIONS),
        overwrite(approved["id"], VIEW_CHANNEL | READ_MESSAGE_HISTORY | USE_APPLICATION_COMMANDS, SEND_MESSAGES | THREAD_PERMISSIONS),
        overwrite(linked["id"], VIEW_CHANNEL | READ_MESSAGE_HISTORY | USE_APPLICATION_COMMANDS, SEND_MESSAGES | THREAD_PERMISSIONS),
        bot_access(bot["id"]),
    ]
    clans_private = [overwrite(guild_id, deny=VIEW_CHANNEL | THREAD_PERMISSIONS), bot_access(bot["id"])]
    council_only = [
        overwrite(guild_id, deny=VIEW_CHANNEL | THREAD_PERMISSIONS),
        overwrite(leader["id"], VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY),
        overwrite(officer["id"], VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY),
        bot_access(bot["id"]),
    ]
    admin_only = [
        overwrite(guild_id, deny=VIEW_CHANNEL | THREAD_PERMISSIONS),
        overwrite(guild_info["owner_id"], VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY | ADD_REACTIONS | USE_APPLICATION_COMMANDS, target_type=1),
        bot_access(bot["id"]),
    ]
    voice_category_perms = [
        overwrite(guild_id, deny=VIEW_CHANNEL | CONNECT),
        bot_access(bot["id"], voice=True),
    ]
    voice_lobby_perms = [
        overwrite(guild_id, VIEW_CHANNEL | CONNECT, SPEAK),
        overwrite(approved["id"], VIEW_CHANNEL | CONNECT, SPEAK),
        overwrite(linked["id"], VIEW_CHANNEL | CONNECT, SPEAK),
        bot_access(bot["id"], voice=True),
    ]

    general = find_or_create_channel(token, guild_id, "🌳 NEMETON • COMECE AQUI", 4, ("NEMETON",), permissions=public_read, position=0)
    # Categories created by the first provisioner locked the bot out. Without
    # Administrator we create clean replacements instead of touching them.
    clans = find_or_create_channel(token, guild_id, "⚔️ CLÃS • POLÍTICA E GUERRA", 4, ("CLÃS",) if administrator else (), permissions=clans_private, position=1)
    voice = find_or_create_channel(token, guild_id, "🔊 VOZ • PROXIMIDADE", 4, ("VOZ POR PROXIMIDADE",) if administrator else (), permissions=voice_category_perms, position=2)
    admin = find_or_create_channel(token, guild_id, "🔐 ADMINISTRAÇÃO", 4, ("ADMINISTRAÇÃO", "ADMINISTRACAO"), permissions=admin_only, position=3)

    welcome = find_or_create_channel(token, guild_id, "🌿・boas-vindas", 0, ("boas-vindas",), general["id"], public_read_only,
                                     "Seu primeiro passo: aprovação, vínculo e entrada no Nemeton.", 0)
    rules = find_or_create_channel(token, guild_id, "📜・regras-e-territórios", 0, ("regras",), general["id"], public_read_only,
                                   "Regras curtas, proteção de santuários e risco dos clãs.", 1)
    alerts = find_or_create_channel(token, guild_id, "📢・avisos-e-eventos", 0, ("avisos",), general["id"], public_read_only,
                                    "Dragon, Wither, expedições, manutenções e alertas de território.", 2)
    global_chat = find_or_create_channel(token, guild_id, "💬・chat-global", 0, ("chat-global",) if administrator else (), general["id"], approved_only,
                                         "Conversa integrada em tempo real com o Minecraft.", 3)
    recruitment = find_or_create_channel(token, guild_id, "🛡️・recrutamento-de-clãs", 0, ("recrutamento",) if administrator else (), general["id"], approved_only,
                                          "Apresente seu clã, procure companheiros e aceite o risco da guerra.", 4)
    commands = find_or_create_channel(token, guild_id, "🤖・central-de-comandos", 0, ("comandos",) if administrator else (), general["id"], approved_read_only,
                                      "Guias dos comandos Minecraft e atalhos slash do Discord.", 5)
    suggestions = find_or_create_channel(token, guild_id, "💡・sugestões-e-votação", 0, ("sugestões", "sugestoes"), general["id"], approved_only,
                                         "Envie uma ideia por mensagem. O bot adiciona ✅ e ❌ para a comunidade votar.", 6)
    council = find_or_create_channel(token, guild_id, "👑・conselho-dos-líderes", 0, (), clans["id"], council_only,
                                     "Diplomacia, alianças, agendas e acordos entre líderes e vice-líderes.", 0)
    voice_lobby = find_or_create_channel(token, guild_id, "🌳 Lobby do Nemeton", 2, ("Lobby de Proximidade",), voice["id"], voice_lobby_perms, position=0)
    dm_log = find_or_create_channel(token, guild_id, "🔐・dm-do-bot", 0, ("dm-do-bot", "dm-bot"), admin["id"], admin_only,
                                    "Log privado das mensagens diretas enviadas ao bot. Contém códigos de vínculo e dados pessoais; não compartilhe prints.", 0)

    try:
        request(token, "PUT", f"/guilds/{guild_id}/members/{guild_info['owner_id']}/roles/{approved['id']}")
    except RuntimeError:
        pass

    invite_url = ""
    try:
        invite = request(token, "POST", f"/channels/{welcome['id']}/invites", {"max_age": 0, "max_uses": 0, "temporary": False, "unique": False})
        invite_url = "https://discord.gg/" + invite["code"]
    except RuntimeError:
        pass

    art = "https://raw.githubusercontent.com/dev-netinho/nemeton/main/assets/discord/nemeton-welcome.png"
    post_once(token, welcome["id"], "welcome", [embed(
        "🌳 O Nemeton despertou — Survival Vanilla+ (0% Pay-to-Win)",
        "Um mundo persistente crossplay **Java (`26.3 / 26.4.1`)**, **Bedrock (`26.40–26.71`)** e **Horizon (Rust Edition)**.\n"
        "• **Java / Horizon:** `nemeton.olua.me` (`/register` e `/login`)\n"
        "• **Bedrock (`26.40–26.71`):** `nemeton.olua.me` porta `443` (login automático · 1 clique no site)\n"
        "• **Site:** https://nemeton.olua.me • **Mapa ao vivo:** https://mapa-nemeton.olua.me",
        0x5DBB8A,
        [("① Vincule o Discord (obrigatório)", "Ao entrar no Minecraft pela 1ª vez, aparece um código de 4 dígitos. Envie esse código por **DM ao bot** aqui no Discord e reconecte — isso libera entrada, voz por proximidade e **alarmes urgentes de cerco por DM**.", False),
         ("② Escolha seu caminho", "**Santuário (`/santuario`)** = paz impenetrável (até 4 chunks). **Clãs (`/clan` + `/cerco` + `/coroa`)** = PvP aberto 24/7, guerra real com TNT, Troféus roubáveis e disputa mensal pela **Coroa da Clareira**.", False),
         ("③ Comece na Clareira", "Use `/tutorial` (Voo Cinematográfico + Dioramas 3D), `/ponto` (5 checkpoints iguais para todos — 0% P2W) + `/tpa` (teleporte entre jogadores), `/guia` (livro completo), `/menu` (painel Bedrock), `/mercado` (Mercado Offline da Mara em Esmeraldas/Diamantes), `/apoiador` (cosméticos 0% Pay-to-Win), `/mods itens` (GUI visual 3×3) e fale com os 5 guias em `X 1340 · Y 72 · Z 1460`.", False),
         ("④ Voz por Proximidade (sem modpack)", "Funciona em **Java, Bedrock e Horizon**! Com a conta vinculada, basta entrar no canal de voz **`🔊 🌳 Lobby do Nemeton`** aqui no Discord. Quando você se aproxima a até **48 blocos** (24 verticais) de outros jogadores no Minecraft, o bot move vocês automaticamente para uma sala privada — e devolve ao Lobby ao se afastar mais de **56 blocos**.", False)],
        art)])
    post_once(token, rules["id"], "rules", [embed(
        "📜 O Pacto do Nemeton — 1 Mapa, 2 Contratos",
        "Conflito real existe para quem busca guerra; paz absoluta existe para quem quer construir. **0% pay-to-win e zero moeda virtual.**",
        0xD4A85A,
        [("🏡 Santuário Pessoal (`/santuario` — Paz Absoluta)", "Protege até **1.024 blocos² conectados** (seleção bloco a bloco com a **Enxada de Demarcação** via `/santuario marcar` de mão vazia + bordas em poeira `/santuario borda`) com **entrada bloqueada (`ENTRY=DENY`)** para quem não está no `/santuario confiar`. Sem PvP, sem TNT/explosões e sem roubo.", False),
         ("⚔️ Clãs, Cerco 24/7 & Troféus Roubáveis (`/clan` · `/cerco` · `/coroa`)", "Territórios de Clã (até **12.800 blocos² conectados** demarcados bloco a bloco com `/clan claim` + bordas em poeira `/clan borda`) têm **PvP aberto 24/7**, abrigam o **Cofre** e os **4 Troféus físicos de Boss** (geram pontos contínuos para a **Coroa da Clareira**).\n• Ative uma **`Carga de Cerco`** a até **64 blocos** do Clã rival → **DM urgente** no Discord + menção `@cargo` → **3 min de preparo** → **30 min de cerco ativo** (Obsidiana = **5 TNTs**, Crying Obsidian / Respawn Anchor = **6 TNTs**).\n• Saque real de baús, **50% do Cofre** e **roubo físico dos Troféus expostos** → **12h de escudo** após o cerco.", False),
         ("👑 Os 4 Grandes Bosses, Supply Drops & Mercado Offline", "**Wither**, **Dragão do End**, **Elder Guardian** e **Warden** dropam núcleos de Relíquias (incl. `Tridente das Marés` e `Botas do Eco Silencioso`), Essências e Troféus de Clã. Elder Guardian e Warden têm **rituais 100% Survival de re-invocação** (`Oferenda das Marés` e `Oferenda do Eco`).\n• **Diário:** Supply Drops no mundo aberto anunciados aqui.\n• **Mensal:** o Clã #1 em `/coroa` ganha **Estátuas na Clareira** e o título **`Campeão do Mês`**.\n• **Mercado Offline da Mara (`/mercado`):** compra e venda offline 100% em **Esmeraldas e Diamantes físicos**.", False),
         ("✨ Apoiador 0% Pay-to-Win (`/apoiador`)", "Quem apoia a hospedagem do Nemeton (Passe Mensal 30d ou Vitalício) recebe **6 regalias 100% cosméticas e de conforto seguro**: cargo `✨ Apoiador` + cor/gradiente de nick + título, `/fly` seguro exclusivo na Clareira e no próprio Santuário (com anti-queda), partículas sutis (desligam em PvP/Cerco) + efeito de entrada + `/hat` + `/armorstand`, nome no **Mural de Apoiadores** da Clareira, `/craft`/`/loom`/`/stonecutter` fora de combate (**sem `/enderchest`**) e flair de território/tag do Clã.", False),
         ("🛡️ Limites e Respeito", "Proibido hack, x-ray, duping, assédio ou grief fora das mecânicas oficiais. Lápide (`/lapide`) guarda seus itens em barril privado ao morrer.", False)])])
    post_once(token, commands["id"], "commands", [
        embed("🎮 Primeiros Passos, Checkpoints, TPA & Sobrevivência", "`/tutorial` (`/jornada`) Jornada do Nemeton (voo cinematográfico, dioramas 3D e 6 capítulos) • `/ponto` (`/home`, `/checkpoint`) abre a GUI/Form de até **5 checkpoints iguais para todos (0% P2W)** no Overworld, Nether e The End • `/ponto marcar <nome>` (`/sethome [nome]`) • `/ponto ir <nome>` (`/home <nome>`) • `/ponto remover <nome>` (`/delhome <nome>`) • `/ponto lista`\n`/tpa <nick>` • `/tpahere <nick>` • `/tpaccept` • `/tpadeny` (expira em `60s`, warmup `3s` parado, cooldown `60s` — bloqueados em combate, Cerco/Raid, Santuário `ENTRY=DENY` e Clã alheio)\n`/guia` livro completo • `/menu` painel Bedrock • `/kit` kit inicial • `/kit lascado` cobre (10m) • `/nemeton` voltar à Clareira • `/mapa` mapa ao vivo • `/mercado` loja offline da Mara • `/troca <nick>` troca presencial • `/mochila` bolsa 27 slots • `/lapide` última morte", 0x65B891),
        embed("🏡 Santuário Pessoal (Impenetrável)", "`/santuario marcar` (mão vazia → Enxada de Demarcação) • `confirmar` • `cancelar` • `borda` (poeira nas fronteiras) • `info` • `remover` • `confiar <jogador>` • `desconfiar <jogador>`\nAté **1.024 blocos² conectados** bloco a bloco com entrada bloqueada para não-confiados, sem PvP e sem explosões.", 0x6DA9D2),
        embed("⚔️ Clãs, Cerco 24/7 & Coroa da Clareira", "`/clan criar <nome> <tag>` • `convidar` • `aceitar` • `promover` • `claim` (mão vazia → Enxada) • `confirmar` • `borda` • `unclaim` • `confiar` • `cofre definir|depositar` • `aliar` • `chat` • `info`\n`/cerco status` • `/cerco ajuda` • `/coroa` (ranking mensal + Boss da Semana + Troféus ativos).\nNo Discord: `/coroa`, `/clan status`, `/clan recrutar`, `/raid agenda`, `/online`.", 0xD86C5B),
        embed("✨ Nemeton+ (GUI Visual 3×3 sem Modpack)", "`/mods` guia • `/mods itens` abre o **catálogo visual 3×3** com todas as receitas montadas • `/mods restaurar` corrige visual antigo.\n• **Relíquias:** `Lâmina do Nemeton`, `Machado do Guardião` (Wither), `Peitoral Sentinela` (Dragão), `Tridente das Marés` (Elder Guardian) e `Botas do Eco Silencioso` (Warden).\n• **Rituais & Guerra:** `Carga de Cerco`, `Oferenda das Marés` (altar Prismarino + Lanterna do Mar) e `Oferenda do Eco` (altar Sculk + Shrieker/Sensor).", 0x9B6BFF),
        embed("🌟 Apoiador — 0% Pay-to-Win (`/apoiador`)", "`/apoiador` (ou `/vip`) abre o painel cosmético • `/fly` voo seguro exclusivo na Clareira e próprio Santuário • `/hat` • `/armorstand` (ou Shift+Clique Direito em Suportes no Santuário/Clã) • `/craft` • `/loom` • `/stonecutter` (bloqueados em combate e Cerco; **sem `/enderchest`**) • `/apoiador mensagem <texto>` • Apoie via Pix/Cartão em https://nemeton.olua.me/#apoiar.", 0xF5B349),
        embed("🔊 Voz por Proximidade (Java, Bedrock & Horizon — Sem Modpack)", "1. Vincule sua conta enviando o código de 4 dígitos por DM ao bot.\n2. Entre no canal de voz **`🌳 Lobby do Nemeton`** (categoria `🔊 VOZ • PROXIMIDADE`) — lá você fica mutado até encontrar alguém no mundo.\n3. Chegou a até **48 blocos horizontais** (**24 verticais**) de outro jogador? O bot cria e move vocês automaticamente para uma sala de voz dinâmica! Ao afastar **56+ blocos** (`48 + 8` de margem), você volta sozinho para o Lobby.", 0x38BDF8),
    ])
    post_once(token, recruitment["id"], "recruitment", [embed(
        "🛡️ Encontre sua bandeira",
        "Líderes: apresentem **nome, tag, estilo de jogo, horários e objetivo**. Jogadores: contem o que gostam de construir ou explorar.",
        0x8B73D1,
        [("⚠️ Antes de aceitar", "Territórios de Clã têm **PvP aberto 24/7**, **Cerco com Carga de Cerco** e disputa pela **Coroa da Clareira** (`/coroa`). Seu **Santuário pessoal** continua 100% impenetrável.", False),
         ("🤝 Recrutamento", "O líder ou vice pode usar `/clan recrutar @pessoa`; no Minecraft, o convidado confirma com `/clan aceitar`.", False)])])
    post_once(token, council["id"], "council", [embed(
        "👑 Conselho das bandeiras",
        "Canal reservado a líderes e vice-líderes. Organizem alianças, eventos, horários de raid e resolvam disputas antes que virem confusão.",
        0xF0B85B,
        [("🏰 Diplomacia", "Acordos não substituem os comandos de aliança e acesso dentro do jogo.", False),
         ("📅 Agenda", "Use `/raid agenda`; o defensor escolhe uma das três janelas propostas.", False)])])
    post_once(token, alerts["id"], "alerts", [embed(
        "📢 O sino da clareira",
        "Este canal anuncia **4 Grandes Bosses** (Wither, Dragão, Elder Guardian e Warden), **Supply Drops diários**, **Cercos 24/7**, **Coroa da Clareira (`/coroa`)** e novidades da comunidade sem encher o chat de spam.",
        0x4FAFC1)])
    post_once(token, suggestions["id"], "suggestions", [embed(
        "💡 A clareira escuta",
        "Envie **uma sugestão por mensagem** e explique o que ela melhora no servidor. O bot colocará ✅ e ❌ para a comunidade votar.",
        0x83A95C,
        [("✅ Ideia aprovada", "Sugestões escolhidas podem render ao autor uma lembrança cosmética, item comemorativo ou crédito no projeto — nunca vantagem injusta.", False),
         ("🧪 Antes de implementar", "A votação orienta a decisão, mas compatibilidade Java/Bedrock, desempenho e segurança continuam obrigatórios.", False)])])
    post_once(token, dm_log["id"], "dm_log", [embed(
        "🔐 Caixa de entrada privada do bot",
        "Toda DM enviada ao bot será espelhada aqui para auditoria e suporte. Este canal é restrito porque pode conter código de vínculo, dúvida pessoal ou dado sensível.",
        0x8F7BD8,
        [("Segurança", "`@everyone`, `@here` e menções vindas da DM são neutralizadas pelo plugin antes de postar.", False),
         ("Uso correto", "Use este canal só para suporte e auditoria. Não publique prints de DMs fora da administração.", False)])])

    result = {
        "guild_id": guild_id,
        "guild_name": "Nemeton • Survival Comunitário" if administrator else guild_info["name"],
        "administrator": administrator,
        "owner_id": guild_info["owner_id"],
        "bot_user_id": bot["id"],
        "approved_role_id": approved["id"],
        "linked_role_id": linked["id"],
        "clan_leader_role_id": leader["id"],
        "clan_officer_role_id": officer["id"],
        "clan_member_role_id": member["id"],
        "supporter_role_id": supporter["id"],
        "general_category_id": general["id"],
        "clans_category_id": clans["id"],
        "voice_category_id": voice["id"],
        "admin_category_id": admin["id"],
        "welcome_channel_id": welcome["id"],
        "rules_channel_id": rules["id"],
        "alerts_channel_id": alerts["id"],
        "global_chat_channel_id": global_chat["id"],
        "recruitment_channel_id": recruitment["id"],
        "commands_channel_id": commands["id"],
        "suggestions_channel_id": suggestions["id"],
        "dm_log_channel_id": dm_log["id"],
        "leaders_channel_id": council["id"],
        "voice_lobby_id": voice_lobby["id"],
        "invite_url": invite_url,
    }
    keep = set(result.values())
    if administrator:
        cleanup_legacy(token, guild_id, keep, general["id"], approved_only)
    cleanup_defaults(token, guild_id, keep)
    harden_channel_permissions(token, guild_id, clans["id"])
    if root:
        apply_server_config(root, result, invite_url)
    json.dump(result, sys.stdout, ensure_ascii=False, indent=2)
    print()


if __name__ == "__main__":
    main()
