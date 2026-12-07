package dev.axocraft.dupetest;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side, one-time death inventory recovery.
 *
 * Death contents are snapshotted before vanilla death processing and the
 * player's inventory is cleared so vanilla cannot drop a second copy.
 * A snapshot is consumed atomically by /geri al and cannot be replayed.
 */
public final class DupeTestMod implements ModInitializer {
    private static final Map<UUID, DeathRecord> RECORDS = new ConcurrentHashMap<>();

    private record DeathRecord(List<ItemStack> slots, long createdAt) {
        private DeathRecord {
            slots = slots.stream().map(ItemStack::copy).toList();
        }
    }

    @Override
    public void onInitialize() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damageAmount) -> {
            if (!(entity instanceof ServerPlayerEntity player)) return true;

            var inventory = player.getInventory();
            List<ItemStack> snapshot = new ArrayList<>(inventory.size());
            for (int slot = 0; slot < inventory.size(); slot++) {
                snapshot.add(inventory.getStack(slot).copy());
            }

            boolean hasItems = snapshot.stream().anyMatch(stack -> !stack.isEmpty());
            if (hasItems) {
                RECORDS.put(player.getUuid(), new DeathRecord(snapshot, System.currentTimeMillis()));
                // Prevent vanilla death drops: the recoverable copy is the sole copy.
                inventory.clear();
            } else {
                RECORDS.remove(player.getUuid());
            }
            return true;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(CommandManager.literal("geri")
                .executes(context -> showStatus(context.getSource().getPlayer()))
                .then(CommandManager.literal("al")
                    .executes(context -> restore(context.getSource().getPlayer())))
                .then(CommandManager.literal("test")
                    .executes(context -> runReplayProtectionCheck(context.getSource().getPlayer())))
            )
        );
    }

    private static int showStatus(ServerPlayerEntity player) {
        DeathRecord record = RECORDS.get(player.getUuid());
        if (record == null) {
            player.sendMessage(Text.literal("Kayıtlı ölüm envanterin yok.").formatted(Formatting.RED), false);
            return 0;
        }
        long ageMinutes = Math.max(0L, (System.currentTimeMillis() - record.createdAt()) / 60_000L);
        int itemSlots = (int) record.slots().stream().filter(stack -> !stack.isEmpty()).count();
        player.sendMessage(Text.literal("Ölüm kaydın hazır: " + itemSlots
            + " dolu slot. Kayıt yaşı: " + ageMinutes + " dakika.").formatted(Formatting.GREEN), false);
        player.sendMessage(Text.literal("Geri yüklemek için /geri al yaz. Kayıt tek kullanımlıktır.")
            .formatted(Formatting.YELLOW), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int restore(ServerPlayerEntity player) {
        DeathRecord record = RECORDS.get(player.getUuid());
        if (record == null) {
            player.sendMessage(Text.literal("Geri yüklenecek ölüm kaydı bulunamadı veya daha önce kullanıldı.")
                .formatted(Formatting.RED), false);
            return 0;
        }

        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (!inventory.getStack(slot).isEmpty()) {
                player.sendMessage(Text.literal("Eşyaların karışmaması için önce envanterini boşalt.")
                    .formatted(Formatting.RED), false);
                return 0;
            }
        }

        // Remove first; this makes a second command/replay unable to claim the same record.
        if (!claimRecord(RECORDS, player.getUuid(), record)) {
            player.sendMessage(Text.literal("Bu kayıt zaten kullanılmış.").formatted(Formatting.RED), false);
            return 0;
        }

        for (int slot = 0; slot < record.slots().size() && slot < inventory.size(); slot++) {
            inventory.setStack(slot, record.slots().get(slot).copy());
        }
        player.playerScreenHandler.sendContentUpdates();
        player.sendMessage(Text.literal("Ölüm envanterin eski slotlarıyla geri yüklendi.")
            .formatted(Formatting.GREEN), false);
        return Command.SINGLE_SUCCESS;
    }

    private static boolean claimRecord(Map<UUID, DeathRecord> records, UUID playerId, DeathRecord record) {
        return records.remove(playerId, record);
    }

    /**
     * Runs 1,000 replay attempts against an isolated test record.
     * This does not touch or duplicate the player's real inventory.
     */
    private static int runReplayProtectionCheck(ServerPlayerEntity player) {
        if (!RECORDS.containsKey(player.getUuid())) {
            player.sendMessage(Text.literal("Önce bir ölüm kaydı oluştur; ardından /geri test yaz.")
                .formatted(Formatting.YELLOW), false);
            return 0;
        }

        Map<UUID, DeathRecord> isolatedTest = new ConcurrentHashMap<>();
        UUID testId = UUID.randomUUID();
        DeathRecord testRecord = new DeathRecord(List.of(), System.currentTimeMillis());
        isolatedTest.put(testId, testRecord);

        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        for (int attempt = 0; attempt < 1000; attempt++) {
            if (claimRecord(isolatedTest, testId, testRecord)) {
                accepted.incrementAndGet();
            } else {
                rejected.incrementAndGet();
            }
        }

        boolean passed = accepted.get() == 1 && rejected.get() == 999;
        player.sendMessage(Text.literal("1.000 tekrar denemesi tamamlandı.")
            .formatted(Formatting.AQUA), false);
        player.sendMessage(Text.literal("İlk kabul: " + accepted.get()
            + " | Reddedilen tekrar: " + rejected.get())
            .formatted(passed ? Formatting.GREEN : Formatting.RED), false);
        player.sendMessage(Text.literal(passed
            ? "SONUÇ: BAŞARILI — aynı kayıt ikinci kez kullanılamıyor."
            : "SONUÇ: BAŞARISIZ — tekrar kullanım korumasını kontrol et.")
            .formatted(passed ? Formatting.GREEN : Formatting.RED), false);
        player.sendMessage(Text.literal("Test izole kayıt kullandı; gerçek envanterine dokunmadı.")
            .formatted(Formatting.GRAY), false);
        return passed ? Command.SINGLE_SUCCESS : 0;
    }
}
