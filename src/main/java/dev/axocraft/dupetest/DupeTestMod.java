package dev.axocraft.dupetest;

import com.mojang.brigadier.arguments.BoolArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Initial server-side foundation. Death snapshots are copied before vanilla
 * processes the death; the recovery UI and persistent storage are added next.
 */
public final class DupeTestMod implements ModInitializer {
    private static final Map<UUID, List<ItemStack>> DEATH_SNAPSHOTS = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damageAmount) -> {
            if (entity instanceof ServerPlayerEntity player) {
                List<ItemStack> snapshot = new ArrayList<>();
                player.getInventory().main.forEach(stack -> snapshot.add(stack.copy()));
                player.getInventory().armor.forEach(stack -> snapshot.add(stack.copy()));
                player.getInventory().offHand.forEach(stack -> snapshot.add(stack.copy()));
                DEATH_SNAPSHOTS.put(player.getUuid(), List.copyOf(snapshot));
            }
            return true;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(net.minecraft.server.command.CommandManager.literal("geri")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayer();
                    List<ItemStack> snapshot = DEATH_SNAPSHOTS.get(player.getUuid());
                    if (snapshot == null) {
                        player.sendMessage(Text.literal("§cHenüz kayıtlı bir ölüm envanterin yok."), false);
                    } else {
                        player.sendMessage(Text.literal("§aÖlüm envanterin kaydedildi (" + snapshot.size() + " slot kaydı). Menü arayüzü sonraki aşamada eklenecek."), false);
                    }
                    return 1;
                })
            )
        );
    }
}
