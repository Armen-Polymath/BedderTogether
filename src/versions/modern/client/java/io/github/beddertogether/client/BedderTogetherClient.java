package io.github.beddertogether.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.world.level.block.BedBlock;

import java.util.concurrent.ConcurrentHashMap;

public final class BedderTogetherClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ClientBedConnections.initialize();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SleepPose.clear();
            ClientBedConnections.clear();
        });
        ModelLoadingPlugin.register(context -> {
            // A fresh library for every resource reload; old meshes can be reclaimed with the old model set.
            var models = new ConcurrentHashMap<ConnectedBedBlockModel.Key, ConnectedBedBlockModel>();
            context.modifyBlockModelAfterBake().register((model, bake) -> {
                if (!(bake.state().getBlock() instanceof BedBlock bed)) return model;
                ConnectedBedBlockModel wrapper = new ConnectedBedBlockModel(model, bake.state(), models);
                models.put(ConnectedBedBlockModel.key(bed.getColor(), bake.state()), wrapper);
                return wrapper;
            });
        });
    }
}
