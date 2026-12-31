package dev.nemeton.persistence;

import dev.nemeton.domain.*;
import dev.nemeton.state.ServerState;

import java.sql.*;
import java.time.Instant;
import java.util.*;

public final class NemetonRepository {
    private final Database database;
    public NemetonRepository(Database database) { this.database = database; }

    public ServerState load() {
        return database.transaction(connection -> {
            ServerState state = new ServerState();
            Map<UUID, Clan> clans = new HashMap<>();
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clans"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Clan.BlockPoint coffer = rs.getString("coffer_world") == null ? null : new Clan.BlockPoint(
                            rs.getString("coffer_world"), rs.getInt("coffer_x"), rs.getInt("coffer_y"), rs.getInt("coffer_z"));
                    Clan clan = new Clan(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("tag"),
                            UUID.fromString(rs.getString("owner_uuid")), WarState.valueOf(rs.getString("war_state")),
                            instant(rs, "war_changed_at"), instant(rs, "war_locked_until"), rs.getInt("coffer_diamonds"), coffer);
                    clan.setDiscord(rs.getString("discord_role_id"), rs.getString("discord_text_id"), rs.getString("discord_voice_id"));
                    clans.put(clan.id(), clan);
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_members"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Clan clan = clans.get(UUID.fromString(rs.getString("clan_id")));
                    if (clan != null) clan.addMember(UUID.fromString(rs.getString("player_uuid")), ClanRole.valueOf(rs.getString("role")));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_claim_areas"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Clan clan = clans.get(UUID.fromString(rs.getString("clan_id")));
                    if (clan != null) {
                        clan.addClaimArea(new TerritoryBox(
                                UUID.fromString(rs.getString("id")),
                                rs.getString("world_name"),
                                rs.getInt("min_x"),
                                rs.getInt("min_z"),
                                rs.getInt("max_x"),
                                rs.getInt("max_z")));
                    }
                }
            }
            clans.values().forEach(state::addClan);
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM sanctuary_areas"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    TerritoryBox area = new TerritoryBox(
                            UUID.fromString(rs.getString("id")),
                            rs.getString("world_name"),
                            rs.getInt("min_x"),
                            rs.getInt("min_z"),
                            rs.getInt("max_x"),
                            rs.getInt("max_z"));
                    state.addSanctuaryArea(area, UUID.fromString(rs.getString("owner_uuid")));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM sanctuary_trust"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) state.trustSanctuary(UUID.fromString(rs.getString("owner_uuid")), UUID.fromString(rs.getString("trusted_uuid")));
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_trust"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) state.trustClan(UUID.fromString(rs.getString("clan_id")), UUID.fromString(rs.getString("trusted_uuid")));
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM alliances"); ResultSet rs = statement.executeQuery()) {
                while (rs.next()) state.putAlliance(new Alliance(UUID.fromString(rs.getString("clan_a")), UUID.fromString(rs.getString("clan_b")), Alliance.Status.valueOf(rs.getString("status")), rs.getBoolean("access_granted"), instant(rs, "truce_until")));
            }
            loadClanEnemies(connection, state);
            loadRaids(connection, state);
            loadSieges(connection, state);
            loadTrophies(connection, state);
            loadSupporters(connection, state);
            loadCheckpoints(connection, state);
            return state;
        });
    }

    private void loadClanEnemies(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_enemies"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                state.putClanEnemy(ClanEnemy.of(
                        UUID.fromString(rs.getString("clan_a")),
                        UUID.fromString(rs.getString("clan_b")),
                        UUID.fromString(rs.getString("declared_by_clan")),
                        rs.getTimestamp("created_at").toInstant()));
            }
        }
    }

    private void loadCheckpoints(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM player_checkpoints"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                state.putCheckpoint(new PlayerCheckpoint(
                        UUID.fromString(rs.getString("player_uuid")),
                        rs.getString("name_lower"),
                        rs.getString("display_name"),
                        rs.getString("world_name"),
                        rs.getDouble("x"),
                        rs.getDouble("y"),
                        rs.getDouble("z"),
                        rs.getFloat("yaw"),
                        rs.getFloat("pitch"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant()));
            }
        }
    }

    private void loadSupporters(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM supporters"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                state.putSupporter(readSupporter(rs));
            }
        }
    }

    private void loadTrophies(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_trophies"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                ClanTrophy trophy = new ClanTrophy(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("clan_id")),
                        BossType.valueOf(rs.getString("boss_type")),
                        rs.getString("world_name"),
                        rs.getInt("block_x"),
                        rs.getInt("block_y"),
                        rs.getInt("block_z"),
                        UUID.fromString(rs.getString("placed_by")),
                        rs.getTimestamp("placed_at").toInstant(),
                        rs.getTimestamp("last_scored_at").toInstant());
                state.addTrophy(trophy);
            }
        }
    }

    private void loadSieges(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM clan_sieges WHERE state NOT IN ('COMPLETED','CANCELLED')"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                String attackerClan = rs.getString("attacker_clan_id");
                Siege siege = new Siege(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("defender_clan_id")),
                        UUID.fromString(rs.getString("attacker_uuid")),
                        rs.getString("attacker_name"),
                        attackerClan == null ? null : UUID.fromString(attackerClan),
                        SiegeState.valueOf(rs.getString("state")),
                        rs.getString("origin_world"),
                        rs.getInt("origin_x"),
                        rs.getInt("origin_y"),
                        rs.getInt("origin_z"),
                        rs.getTimestamp("declared_at").toInstant(),
                        rs.getTimestamp("active_at").toInstant(),
                        rs.getTimestamp("ends_at").toInstant(),
                        rs.getTimestamp("shield_until").toInstant(),
                        rs.getInt("breaches"),
                        rs.getInt("coffer_looted"));
                state.addSiege(siege);
            }
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT clan_id, shield_until FROM clan_siege_shields WHERE shield_until > CURRENT_TIMESTAMP(3)"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                state.setSiegeShield(UUID.fromString(rs.getString("clan_id")), rs.getTimestamp("shield_until").toInstant());
            }
        }
    }

    private void loadRaids(Connection connection, ServerState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM raids WHERE state NOT IN ('COMPLETED','CANCELLED')"); ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                List<Instant> slots = List.of(rs.getTimestamp("slot_one").toInstant(), rs.getTimestamp("slot_two").toInstant(), rs.getTimestamp("slot_three").toInstant());
                Integer chosen = (Integer) rs.getObject("chosen_slot");
                String winner = rs.getString("winner_id");
                Raid raid = new Raid(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("attacker_id")),
                        UUID.fromString(rs.getString("defender_id")), RaidState.valueOf(rs.getString("state")), rs.getInt("stake"), slots,
                        rs.getTimestamp("choice_deadline").toInstant(), chosen, instant(rs, "starts_at"), instant(rs, "ends_at"),
                        rs.getInt("capture_seconds"), winner == null ? null : UUID.fromString(winner));
                state.addRaid(raid);
            }
        }
    }

    public void insertClan(Clan clan) {
        database.transaction(c -> { try (PreparedStatement ps = c.prepareStatement("INSERT INTO clans(id,name,tag,owner_uuid,war_state) VALUES(?,?,?,?,?)")) {
            ps.setString(1, clan.id().toString()); ps.setString(2, clan.name()); ps.setString(3, clan.tag()); ps.setString(4, clan.owner().toString()); ps.setString(5, clan.warState().name()); ps.executeUpdate();
        } try (PreparedStatement ps = c.prepareStatement("INSERT INTO clan_members(clan_id,player_uuid,role) VALUES(?,?,?)")) {
            ps.setString(1, clan.id().toString()); ps.setString(2, clan.owner().toString()); ps.setString(3, ClanRole.LEADER.name()); ps.executeUpdate();
        } return null; });
    }
    public void updateClanIdentity(UUID clanId, String name, String tag) {
        update("UPDATE clans SET name=?, tag=? WHERE id=?", name, tag, clanId.toString());
    }
    public void transferClanOwner(UUID clanId, UUID oldOwner, UUID newOwner) {
        database.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE clans SET owner_uuid=? WHERE id=?")) {
                ps.setString(1, newOwner.toString());
                ps.setString(2, clanId.toString());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE clan_members SET role=? WHERE player_uuid=? AND clan_id=?")) {
                ps.setString(1, ClanRole.OFFICER.name());
                ps.setString(2, oldOwner.toString());
                ps.setString(3, clanId.toString());
                ps.executeUpdate();
                ps.setString(1, ClanRole.LEADER.name());
                ps.setString(2, newOwner.toString());
                ps.setString(3, clanId.toString());
                ps.executeUpdate();
            }
            return null;
        });
    }
    public void deleteClan(UUID id) {
        database.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM raids WHERE (attacker_id=? OR defender_id=?) AND state IN ('COMPLETED','CANCELLED')")) {
                ps.setString(1, id.toString());
                ps.setString(2, id.toString());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM clans WHERE id=?")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            }
            return null;
        });
    }
    public void addMember(UUID clan, UUID player, ClanRole role) { update("INSERT INTO clan_members(clan_id,player_uuid,role) VALUES(?,?,?)", clan.toString(), player.toString(), role.name()); }
    public void removeMember(UUID player) { update("DELETE FROM clan_members WHERE player_uuid=?", player.toString()); }
    public void setRole(UUID player, ClanRole role) { update("UPDATE clan_members SET role=? WHERE player_uuid=?", role.name(), player.toString()); }
    public void addClaimArea(UUID clan, TerritoryBox area) {
        update("INSERT INTO clan_claim_areas(id,clan_id,world_name,min_x,min_z,max_x,max_z) VALUES(?,?,?,?,?,?,?)",
                area.id().toString(), clan.toString(), area.world(), area.minX(), area.minZ(), area.maxX(), area.maxZ());
    }
    public void removeClaimArea(UUID areaId) { update("DELETE FROM clan_claim_areas WHERE id=?", areaId.toString()); }
    public void addSanctuaryArea(UUID owner, TerritoryBox area) {
        update("INSERT INTO sanctuary_areas(id,owner_uuid,world_name,min_x,min_z,max_x,max_z) VALUES(?,?,?,?,?,?,?)",
                area.id().toString(), owner.toString(), area.world(), area.minX(), area.minZ(), area.maxX(), area.maxZ());
    }
    public void removeSanctuaryArea(UUID areaId) { update("DELETE FROM sanctuary_areas WHERE id=?", areaId.toString()); }
    public void trustSanctuary(UUID owner, UUID trusted) { update("INSERT IGNORE INTO sanctuary_trust(owner_uuid,trusted_uuid) VALUES(?,?)", owner.toString(), trusted.toString()); }
    public void untrustSanctuary(UUID owner, UUID trusted) { update("DELETE FROM sanctuary_trust WHERE owner_uuid=? AND trusted_uuid=?", owner.toString(), trusted.toString()); }
    public void trustClan(UUID clan, UUID trusted) { update("INSERT IGNORE INTO clan_trust(clan_id,trusted_uuid) VALUES(?,?)", clan.toString(), trusted.toString()); }
    public void untrustClan(UUID clan, UUID trusted) { update("DELETE FROM clan_trust WHERE clan_id=? AND trusted_uuid=?", clan.toString(), trusted.toString()); }
    public void saveClanRuntime(Clan clan) {
        update("UPDATE clans SET war_state=?,war_changed_at=?,war_locked_until=?,coffer_diamonds=?,coffer_world=?,coffer_x=?,coffer_y=?,coffer_z=?,discord_role_id=?,discord_text_id=?,discord_voice_id=? WHERE id=?",
                clan.warState().name(), timestamp(clan.warChangedAt()), timestamp(clan.warLockedUntil()), clan.cofferDiamonds(),
                clan.coffer() == null ? null : clan.coffer().world(), clan.coffer() == null ? null : clan.coffer().x(),
                clan.coffer() == null ? null : clan.coffer().y(), clan.coffer() == null ? null : clan.coffer().z(),
                clan.discordRoleId(), clan.discordTextId(), clan.discordVoiceId(), clan.id().toString());
    }
    public void insertRaid(Raid raid) {
        update("INSERT INTO raids(id,attacker_id,defender_id,state,stake,slot_one,slot_two,slot_three,choice_deadline) VALUES(?,?,?,?,?,?,?,?,?)",
                raid.id().toString(), raid.attackerId().toString(), raid.defenderId().toString(), raid.state().name(), raid.stake(),
                timestamp(raid.slots().get(0)), timestamp(raid.slots().get(1)), timestamp(raid.slots().get(2)), timestamp(raid.choiceDeadline()));
    }
    public void reserveRaid(Raid raid) {
        database.transaction(connection -> {
            try (PreparedStatement reserve = connection.prepareStatement("UPDATE clans SET coffer_diamonds=coffer_diamonds-? WHERE id=? AND coffer_diamonds>=?")) {
                for (UUID clan : List.of(raid.attackerId(), raid.defenderId())) {
                    reserve.setInt(1, raid.stake()); reserve.setString(2, clan.toString()); reserve.setInt(3, raid.stake());
                    if (reserve.executeUpdate() != 1) throw new IllegalStateException("Saldo do cofre mudou durante a declaração.");
                }
            }
            try (PreparedStatement ps = connection.prepareStatement("INSERT INTO raids(id,attacker_id,defender_id,state,stake,slot_one,slot_two,slot_three,choice_deadline) VALUES(?,?,?,?,?,?,?,?,?)")) {
                Object[] values = {raid.id().toString(), raid.attackerId().toString(), raid.defenderId().toString(), raid.state().name(), raid.stake(), timestamp(raid.slots().get(0)), timestamp(raid.slots().get(1)), timestamp(raid.slots().get(2)), timestamp(raid.choiceDeadline())};
                for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]); ps.executeUpdate();
            }
            return null;
        });
    }
    public void settleRaid(Raid raid, UUID winner, int prize) {
        database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE clans SET coffer_diamonds=coffer_diamonds+? WHERE id=?")) { ps.setInt(1, prize); ps.setString(2, winner.toString()); ps.executeUpdate(); }
            try (PreparedStatement ps = connection.prepareStatement("UPDATE raids SET state='COMPLETED',winner_id=?,capture_seconds=? WHERE id=? AND state='RESTORING'")) {
                ps.setString(1, winner.toString()); ps.setInt(2, raid.captureSeconds()); ps.setString(3, raid.id().toString()); if (ps.executeUpdate() != 1) throw new IllegalStateException("Raid já liquidada.");
            }
            return null;
        });
    }
    public void cancelRaidWithPayouts(Raid raid, int attackerAmount, int defenderAmount) {
        database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE clans SET coffer_diamonds=coffer_diamonds+? WHERE id=?")) {
                if (attackerAmount > 0) { ps.setInt(1, attackerAmount); ps.setString(2, raid.attackerId().toString()); ps.executeUpdate(); }
                if (defenderAmount > 0) { ps.setInt(1, defenderAmount); ps.setString(2, raid.defenderId().toString()); ps.executeUpdate(); }
            }
            try (PreparedStatement ps = connection.prepareStatement("UPDATE raids SET state='CANCELLED' WHERE id=? AND state NOT IN ('COMPLETED','CANCELLED')")) {
                ps.setString(1, raid.id().toString()); if (ps.executeUpdate() != 1) throw new IllegalStateException("Raid já liquidada.");
            }
            return null;
        });
    }
    public void saveRaid(Raid raid) {
        update("UPDATE raids SET state=?,chosen_slot=?,starts_at=?,ends_at=?,capture_seconds=?,winner_id=? WHERE id=?",
                raid.state().name(), raid.chosenSlot(), timestamp(raid.startsAt()), timestamp(raid.endsAt()), raid.captureSeconds(),
                raid.winnerId() == null ? null : raid.winnerId().toString(), raid.id().toString());
    }
    public void saveAlliance(Alliance alliance) {
        update("INSERT INTO alliances(clan_a,clan_b,status,access_granted,truce_until) VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE status=VALUES(status),access_granted=VALUES(access_granted),truce_until=VALUES(truce_until)",
                alliance.clanA().toString(), alliance.clanB().toString(), alliance.status().name(), alliance.accessGranted(), timestamp(alliance.truceUntil()));
    }
    public void deleteAlliance(UUID first, UUID second) {
        update("DELETE FROM alliances WHERE (clan_a=? AND clan_b=?) OR (clan_a=? AND clan_b=?)",
                first.toString(), second.toString(), second.toString(), first.toString());
    }
    public void insertClanEnemy(ClanEnemy enemy) {
        update("INSERT IGNORE INTO clan_enemies(clan_a,clan_b,declared_by_clan,created_at) VALUES(?,?,?,?)",
                enemy.clanA().toString(), enemy.clanB().toString(), enemy.declaredByClan().toString(), timestamp(enemy.createdAt()));
    }
    public void deleteClanEnemy(UUID first, UUID second) {
        update("DELETE FROM clan_enemies WHERE (clan_a=? AND clan_b=?) OR (clan_a=? AND clan_b=?)",
                first.toString(), second.toString(), second.toString(), first.toString());
    }
    public void insertSiege(Siege siege) {
        update("INSERT INTO clan_sieges(id,defender_clan_id,attacker_uuid,attacker_name,attacker_clan_id,state,origin_world,origin_x,origin_y,origin_z,declared_at,active_at,ends_at,shield_until,breaches,coffer_looted) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                siege.id().toString(), siege.defenderClanId().toString(), siege.attackerId().toString(), siege.attackerName(),
                siege.attackerClanId() == null ? null : siege.attackerClanId().toString(), siege.state().name(),
                siege.originWorld(), siege.originX(), siege.originY(), siege.originZ(),
                timestamp(siege.declaredAt()), timestamp(siege.activeAt()), timestamp(siege.endsAt()), timestamp(siege.shieldUntil()),
                siege.breaches(), siege.cofferLooted());
    }
    public void saveSiege(Siege siege) {
        update("UPDATE clan_sieges SET state=?,breaches=?,coffer_looted=? WHERE id=?",
                siege.state().name(), siege.breaches(), siege.cofferLooted(), siege.id().toString());
    }
    public void saveSiegeShield(UUID clanId, Instant shieldUntil) {
        update("INSERT INTO clan_siege_shields(clan_id,shield_until) VALUES(?,?) ON DUPLICATE KEY UPDATE shield_until=VALUES(shield_until)",
                clanId.toString(), timestamp(shieldUntil));
    }
    public int withdrawCofferForSiege(UUID clanId, int amount) {
        if (amount <= 0) return 0;
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE clans SET coffer_diamonds=coffer_diamonds-? WHERE id=? AND coffer_diamonds>=?")) {
                ps.setInt(1, amount);
                ps.setString(2, clanId.toString());
                ps.setInt(3, amount);
                return ps.executeUpdate() == 1 ? amount : 0;
            }
        });
    }
    public void recordBlock(UUID raid, String world, int x, int y, int z, String blockData) {
        update("INSERT IGNORE INTO raid_block_changes(raid_id,world_name,block_x,block_y,block_z,original_block_data) VALUES(?,?,?,?,?,?)",
                raid.toString(), world, x, y, z, blockData);
    }
    public List<BlockChange> blockChanges(UUID raid) {
        return database.transaction(c -> { List<BlockChange> result = new ArrayList<>(); try (PreparedStatement ps = c.prepareStatement("SELECT * FROM raid_block_changes WHERE raid_id=?")) {
            ps.setString(1, raid.toString()); try (ResultSet rs = ps.executeQuery()) { while (rs.next()) result.add(new BlockChange(rs.getString("world_name"), rs.getInt("block_x"), rs.getInt("block_y"), rs.getInt("block_z"), rs.getString("original_block_data"))); }
        } return result; });
    }
    public void reward(UUID player, int diamonds, String reason) { update("INSERT INTO pending_rewards(player_uuid,material,amount,reason) VALUES(?,'DIAMOND',?,?)", player.toString(), diamonds, reason); }

    public void insertTrophy(ClanTrophy trophy) {
        update("INSERT INTO clan_trophies(id,clan_id,boss_type,world_name,block_x,block_y,block_z,placed_by,placed_at,last_scored_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                trophy.id().toString(), trophy.clanId().toString(), trophy.bossType().name(),
                trophy.world(), trophy.x(), trophy.y(), trophy.z(),
                trophy.placedBy().toString(), timestamp(trophy.placedAt()), timestamp(trophy.lastScoredAt()));
    }

    public void deleteTrophy(UUID trophyId) {
        update("DELETE FROM clan_trophies WHERE id=?", trophyId.toString());
    }

    public void updateTrophyScoredAt(UUID trophyId, Instant scoredAt) {
        update("UPDATE clan_trophies SET last_scored_at=? WHERE id=?", timestamp(scoredAt), trophyId.toString());
    }

    public void insertBossKill(BossType bossType, UUID killerId, String killerName, UUID clanId, String participants, String worldName) {
        update("INSERT INTO boss_kills(boss_type,killer_uuid,killer_name,clan_id,participants,world_name) VALUES(?,?,?,?,?,?)",
                bossType.name(), killerId == null ? null : killerId.toString(), killerName,
                clanId == null ? null : clanId.toString(), participants, worldName);
    }

    public void insertMarketListing(MarketListing listing) {
        update("INSERT INTO market_listings(id,seller_uuid,seller_name,item_data,item_material,item_name,item_amount,currency,price,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                listing.id().toString(), listing.sellerId().toString(), listing.sellerName(),
                listing.itemData(), listing.itemMaterial(), listing.itemName(), listing.itemAmount(),
                listing.currency().name(), listing.price(), listing.status().name(), timestamp(listing.createdAt()));
    }

    public List<MarketListing> activeMarketListings(MarketCurrency filter) {
        return database.transaction(connection -> {
            String sql = filter == null
                    ? "SELECT * FROM market_listings WHERE status='ACTIVE' ORDER BY created_at DESC LIMIT 250"
                    : "SELECT * FROM market_listings WHERE status='ACTIVE' AND currency=? ORDER BY created_at DESC LIMIT 250";
            List<MarketListing> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                if (filter != null) ps.setString(1, filter.name());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) result.add(readMarketListing(rs));
                }
            }
            return result;
        });
    }

    public List<MarketListing> activeMarketListingsBySeller(UUID sellerId) {
        return database.transaction(connection -> {
            List<MarketListing> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM market_listings WHERE seller_uuid=? AND status='ACTIVE' ORDER BY created_at DESC")) {
                ps.setString(1, sellerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) result.add(readMarketListing(rs));
                }
            }
            return result;
        });
    }

    public int countActiveMarketListings(UUID sellerId) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM market_listings WHERE seller_uuid=? AND status='ACTIVE'")) {
                ps.setString(1, sellerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    public Optional<MarketListing> findMarketListing(UUID id) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM market_listings WHERE id=?")) {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readMarketListing(rs)) : Optional.empty();
                }
            }
        });
    }

    public boolean purchaseMarketListingAtomically(UUID listingId, UUID buyerId, String buyerName, MarketDelivery sellerPayment) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE market_listings SET status='SOLD', buyer_uuid=?, buyer_name=?, sold_at=CURRENT_TIMESTAMP(3) WHERE id=? AND status='ACTIVE'")) {
                ps.setString(1, buyerId.toString());
                ps.setString(2, buyerName);
                ps.setString(3, listingId.toString());
                if (ps.executeUpdate() != 1) return false;
            }
            insertDeliveryStatement(connection, sellerPayment);
            return true;
        });
    }

    public boolean cancelMarketListingAtomically(UUID listingId, UUID sellerId, MarketDelivery returnedItem) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE market_listings SET status='CANCELLED' WHERE id=? AND seller_uuid=? AND status='ACTIVE'")) {
                ps.setString(1, listingId.toString());
                ps.setString(2, sellerId.toString());
                if (ps.executeUpdate() != 1) return false;
            }
            insertDeliveryStatement(connection, returnedItem);
            return true;
        });
    }

    public void insertMarketDelivery(MarketDelivery delivery) {
        database.transaction(connection -> {
            insertDeliveryStatement(connection, delivery);
            return null;
        });
    }

    public List<MarketDelivery> unclaimedMarketDeliveries(UUID playerId) {
        return database.transaction(connection -> {
            List<MarketDelivery> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM market_deliveries WHERE player_uuid=? AND claimed=FALSE ORDER BY created_at ASC")) {
                ps.setString(1, playerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String cur = rs.getString("currency");
                        result.add(new MarketDelivery(
                                UUID.fromString(rs.getString("id")),
                                UUID.fromString(rs.getString("player_uuid")),
                                MarketDelivery.Type.valueOf(rs.getString("delivery_type")),
                                cur == null ? null : MarketCurrency.valueOf(cur),
                                rs.getInt("currency_amount"),
                                rs.getString("item_data"),
                                rs.getString("summary"),
                                rs.getBoolean("claimed"),
                                rs.getTimestamp("created_at").toInstant()));
                    }
                }
            }
            return result;
        });
    }

    public int countUnclaimedMarketDeliveries(UUID playerId) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM market_deliveries WHERE player_uuid=? AND claimed=FALSE")) {
                ps.setString(1, playerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    public boolean markMarketDeliveryClaimed(UUID deliveryId) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE market_deliveries SET claimed=TRUE, claimed_at=CURRENT_TIMESTAMP(3) WHERE id=? AND claimed=FALSE")) {
                ps.setString(1, deliveryId.toString());
                return ps.executeUpdate() == 1;
            }
        });
    }

    public void addSeasonPoints(String seasonKey, UUID clanId, int trophyDelta, int bossDelta, int siegeDelta, int defenseDelta) {
        int totalDelta = trophyDelta + bossDelta + siegeDelta + defenseDelta;
        update("INSERT INTO season_scores(season_key,clan_id,trophy_points,boss_points,siege_points,defense_points,total_points) VALUES(?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE trophy_points=trophy_points+VALUES(trophy_points), boss_points=boss_points+VALUES(boss_points), "
                        + "siege_points=siege_points+VALUES(siege_points), defense_points=defense_points+VALUES(defense_points), "
                        + "total_points=total_points+VALUES(total_points)",
                seasonKey, clanId.toString(), trophyDelta, bossDelta, siegeDelta, defenseDelta, totalDelta);
    }

    public List<SeasonScore> seasonScores(String seasonKey) {
        return database.transaction(connection -> {
            List<SeasonScore> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM season_scores WHERE season_key=?")) {
                ps.setString(1, seasonKey);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new SeasonScore(
                                rs.getString("season_key"),
                                UUID.fromString(rs.getString("clan_id")),
                                rs.getInt("trophy_points"),
                                rs.getInt("boss_points"),
                                rs.getInt("siege_points"),
                                rs.getInt("defense_points")));
                    }
                }
            }
            return result;
        });
    }

    public Optional<SeasonChampion> findSeasonChampion(String seasonKey) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM season_champions WHERE season_key=?")) {
                ps.setString(1, seasonKey);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readSeasonChampion(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<SeasonChampion> latestSeasonChampion() {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM season_champions ORDER BY season_key DESC LIMIT 1")) {
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readSeasonChampion(rs)) : Optional.empty();
                }
            }
        });
    }

    public void saveSeasonChampion(SeasonChampion champion) {
        String members = String.join(",", champion.memberNames());
        update("INSERT INTO season_champions(season_key,clan_id,clan_name,clan_tag,total_points,member_names,crowned_at) VALUES(?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE clan_id=VALUES(clan_id), clan_name=VALUES(clan_name), clan_tag=VALUES(clan_tag), "
                        + "total_points=VALUES(total_points), member_names=VALUES(member_names), crowned_at=VALUES(crowned_at)",
                champion.seasonKey(), champion.clanId() == null ? null : champion.clanId().toString(),
                champion.clanName(), champion.clanTag(), champion.totalPoints(), members, timestamp(champion.crownedAt()));
    }

    public void saveSupporter(Supporter supporter) {
        update("INSERT INTO supporters(player_uuid,player_name,discord_id,tier,status,started_at,expires_at,payment_provider,external_payment_id,nick_color,title_text,particle_style,join_effect,clan_tag_color,territory_greeting,border_color,updated_at) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE player_name=VALUES(player_name), discord_id=VALUES(discord_id), tier=VALUES(tier), "
                        + "status=VALUES(status), started_at=VALUES(started_at), expires_at=VALUES(expires_at), "
                        + "payment_provider=VALUES(payment_provider), external_payment_id=VALUES(external_payment_id), "
                        + "nick_color=VALUES(nick_color), title_text=VALUES(title_text), particle_style=VALUES(particle_style), "
                        + "join_effect=VALUES(join_effect), clan_tag_color=VALUES(clan_tag_color), "
                        + "territory_greeting=VALUES(territory_greeting), border_color=VALUES(border_color), updated_at=VALUES(updated_at)",
                supporter.playerId().toString(), supporter.playerName(), supporter.discordId(),
                supporter.tier().name(), supporter.status().name(), timestamp(supporter.startedAt()),
                timestamp(supporter.expiresAt()), supporter.paymentProvider().name(), supporter.externalPaymentId(),
                supporter.nickColor(), supporter.titleText(), supporter.particleStyle(),
                supporter.joinEffect(), supporter.clanTagColor(), supporter.territoryGreeting(),
                supporter.borderColor(), timestamp(supporter.updatedAt()));
    }

    public record ApprovedSupporterOrder(
            String orderId,
            UUID playerId,
            String playerName,
            SupporterTier tier,
            String mpPaymentId
    ) { }

    public void upsertKnownPlayer(UUID playerId, String playerName, Instant seenAt) {
        if (playerId == null || playerName == null || playerName.isBlank()) return;
        String cleanName = playerName.trim();
        String lower = cleanName.toLowerCase(Locale.ROOT);
        Timestamp ts = timestamp(seenAt == null ? Instant.now() : seenAt);
        database.transaction(connection -> {
            try (PreparedStatement clear = connection.prepareStatement(
                    "DELETE FROM known_players WHERE player_name_lower=? AND player_uuid<>?")) {
                clear.setString(1, lower);
                clear.setString(2, playerId.toString());
                clear.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO known_players(player_uuid,player_name,player_name_lower,first_seen_at,last_seen_at) "
                            + "VALUES(?,?,?,?,?) "
                            + "ON DUPLICATE KEY UPDATE player_name=VALUES(player_name), "
                            + "player_name_lower=VALUES(player_name_lower), last_seen_at=VALUES(last_seen_at)")) {
                ps.setString(1, playerId.toString());
                ps.setString(2, cleanName);
                ps.setString(3, lower);
                ps.setTimestamp(4, ts);
                ps.setTimestamp(5, ts);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public List<ApprovedSupporterOrder> findApprovedSupporterOrders(int limit) {
        int safeLimit = Math.max(1, Math.min(50, limit));
        return database.transaction(connection -> {
            List<ApprovedSupporterOrder> list = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT order_id,player_uuid,player_name,tier,mp_payment_id "
                            + "FROM supporter_orders WHERE status='APPROVED' "
                            + "ORDER BY approved_at ASC, created_at ASC LIMIT ?")) {
                ps.setInt(1, safeLimit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new ApprovedSupporterOrder(
                                rs.getString("order_id"),
                                UUID.fromString(rs.getString("player_uuid")),
                                rs.getString("player_name"),
                                SupporterTier.valueOf(rs.getString("tier")),
                                rs.getString("mp_payment_id")));
                    }
                }
            }
            return list;
        });
    }

    public boolean markSupporterOrderFulfilled(String orderId, Instant fulfilledAt) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE supporter_orders SET status='FULFILLED', fulfilled_at=? "
                            + "WHERE order_id=? AND status='APPROVED'")) {
                ps.setTimestamp(1, timestamp(fulfilledAt == null ? Instant.now() : fulfilledAt));
                ps.setString(2, orderId);
                return ps.executeUpdate() > 0;
            }
        });
    }

    public Optional<Supporter> findSupporterByExternalPaymentId(String externalPaymentId) {
        if (externalPaymentId == null || externalPaymentId.isBlank()) return Optional.empty();
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM supporters WHERE external_payment_id=?")) {
                ps.setString(1, externalPaymentId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readSupporter(rs)) : Optional.empty();
                }
            }
        });
    }

    public void upsertCheckpoint(PlayerCheckpoint checkpoint) {
        update("INSERT INTO player_checkpoints(player_uuid,name_lower,display_name,world_name,x,y,z,yaw,pitch,created_at,updated_at) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE display_name=VALUES(display_name), world_name=VALUES(world_name), "
                        + "x=VALUES(x), y=VALUES(y), z=VALUES(z), yaw=VALUES(yaw), pitch=VALUES(pitch), updated_at=VALUES(updated_at)",
                checkpoint.playerId().toString(), checkpoint.nameLower(), checkpoint.displayName(), checkpoint.world(),
                checkpoint.x(), checkpoint.y(), checkpoint.z(), checkpoint.yaw(), checkpoint.pitch(),
                timestamp(checkpoint.createdAt()), timestamp(checkpoint.updatedAt()));
    }

    public boolean deleteCheckpoint(UUID playerId, String nameLower) {
        return database.transaction(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM player_checkpoints WHERE player_uuid=? AND name_lower=?")) {
                ps.setString(1, playerId.toString());
                ps.setString(2, nameLower.toLowerCase(Locale.ROOT));
                return ps.executeUpdate() > 0;
            }
        });
    }

    private Supporter readSupporter(ResultSet rs) throws SQLException {
        return new Supporter(
                UUID.fromString(rs.getString("player_uuid")),
                rs.getString("player_name"),
                rs.getString("discord_id"),
                SupporterTier.valueOf(rs.getString("tier")),
                SupporterStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("started_at").toInstant(),
                instant(rs, "expires_at"),
                PaymentProvider.valueOf(rs.getString("payment_provider")),
                rs.getString("external_payment_id"),
                rs.getString("nick_color"),
                rs.getString("title_text"),
                rs.getString("particle_style"),
                rs.getString("join_effect"),
                rs.getString("clan_tag_color"),
                rs.getString("territory_greeting"),
                rs.getString("border_color"),
                rs.getTimestamp("updated_at").toInstant());
    }

    private void insertDeliveryStatement(Connection connection, MarketDelivery delivery) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO market_deliveries(id,player_uuid,delivery_type,currency,currency_amount,item_data,summary,claimed,created_at) VALUES(?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, delivery.id().toString());
            ps.setString(2, delivery.playerId().toString());
            ps.setString(3, delivery.type().name());
            ps.setString(4, delivery.currency() == null ? null : delivery.currency().name());
            ps.setInt(5, delivery.currencyAmount());
            ps.setString(6, delivery.itemData());
            ps.setString(7, delivery.summary());
            ps.setBoolean(8, delivery.claimed());
            ps.setTimestamp(9, timestamp(delivery.createdAt()));
            ps.executeUpdate();
        }
    }

    private MarketListing readMarketListing(ResultSet rs) throws SQLException {
        String buyerId = rs.getString("buyer_uuid");
        return new MarketListing(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("seller_uuid")),
                rs.getString("seller_name"),
                rs.getString("item_data"),
                rs.getString("item_material"),
                rs.getString("item_name"),
                rs.getInt("item_amount"),
                MarketCurrency.valueOf(rs.getString("currency")),
                rs.getInt("price"),
                MarketListing.Status.valueOf(rs.getString("status")),
                buyerId == null ? null : UUID.fromString(buyerId),
                rs.getString("buyer_name"),
                rs.getTimestamp("created_at").toInstant(),
                instant(rs, "sold_at"));
    }

    private SeasonChampion readSeasonChampion(ResultSet rs) throws SQLException {
        String clanId = rs.getString("clan_id");
        String rawMembers = rs.getString("member_names");
        List<String> members = (rawMembers == null || rawMembers.isBlank())
                ? List.of()
                : Arrays.stream(rawMembers.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
        return new SeasonChampion(
                rs.getString("season_key"),
                clanId == null ? null : UUID.fromString(clanId),
                rs.getString("clan_name"),
                rs.getString("clan_tag"),
                rs.getInt("total_points"),
                members,
                rs.getTimestamp("crowned_at").toInstant());
    }

    private void update(String sql, Object... values) {
        database.transaction(connection -> { try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            ps.executeUpdate();
        } return null; });
    }
    private static Instant instant(ResultSet rs, String column) throws SQLException { Timestamp value = rs.getTimestamp(column); return value == null ? null : value.toInstant(); }
    private static Timestamp timestamp(Instant value) { return value == null ? null : Timestamp.from(value); }
    public record BlockChange(String world, int x, int y, int z, String blockData) {}
}
