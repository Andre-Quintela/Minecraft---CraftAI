package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Captura de arena a partir do mundo explorado (ADR-025, HS-12.3). Estratégia mista: até {@code maxStepBlocks} blocos
 * vira passos {@code set_block} (com estado e NBT, revisáveis em diff); acima disso, structure template (.nbt) com um
 * resumo textual. As .nbt do projeto ficam em {@code src/craftai/structures/<ns>/<caminho>.nbt} (fora do jar do mod) e
 * são pré-carregadas no gerenciador de estruturas ({@code -Dcraftai.structures}).
 */
final class ArenaCapture {
    static final String PROP_DIR = "craftai.structures";
    private static final int MAX_SIZE = 48;

    private ArenaCapture() {}

    static JsonElement capture(MinecraftServer server, ServerLevel level, JsonObject p) {
        ServerOps.Region r = ServerOps.Region.of(p);
        Vec3i size = new Vec3i(r.max().getX() - r.min().getX() + 1, r.max().getY() - r.min().getY() + 1, r.max().getZ() - r.min().getZ() + 1);
        if (size.getX() > MAX_SIZE || size.getY() > MAX_SIZE || size.getZ() > MAX_SIZE) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Região maior que a arena máxima (" + MAX_SIZE + "): " + size.toShortString());
        }
        ServerOps.requireLoaded(level, r);
        String mode = Json.str(p, "mode", "auto");
        int maxStepBlocks = Math.max(0, Json.integer(p, "maxStepBlocks", 32));

        // Piso: camada inferior inteira de um único bloco não-ar (ex.: grama do mundo plano) é tratada como chão da arena.
        BlockPos min = r.min();
        String floorBlock = null;
        boolean floor = true;
        for (int x = 0; x < size.getX() && floor; x++) {
            for (int z = 0; z < size.getZ(); z++) {
                BlockState s = level.getBlockState(min.offset(x, 0, z));
                String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(s.getBlock()));
                if (s.isAir() || (floorBlock != null && !floorBlock.equals(id))) {
                    floor = false;
                    break;
                }
                floorBlock = id;
            }
        }

        Map<String, Integer> counts = new TreeMap<>();
        JsonArray blockEntities = new JsonArray();
        JsonArray steps = new JsonArray();
        int yShift = floor ? 0 : 1; // sem piso capturado, os blocos começam em y = 1 (o piso da arena fica em y = 0)
        for (BlockPos pos : BlockPos.betweenClosed(r.min(), r.max())) {
            int ry = pos.getY() - min.getY();
            if (floor && ry == 0) continue;
            BlockState s = level.getBlockState(pos);
            if (s.isAir()) continue;
            String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(s.getBlock()));
            counts.merge(id, 1, Integer::sum);
            String spec = BlockStateParser.serialize(s);
            BlockEntity be = level.getBlockEntity(pos);
            JsonArray rel = Json.pos(pos.getX() - min.getX(), ry + yShift, pos.getZ() - min.getZ());
            if (be != null) {
                CompoundTag tag = be.saveWithoutMetadata(server.registryAccess());
                if (tag.get("components") instanceof CompoundTag c && c.isEmpty()) tag.remove("components"); // ruído no diff
                if (!tag.isEmpty()) spec += tag.toString();
                blockEntities.add(Json.obj("pos", rel.deepCopy(),
                        "type", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())), "nbtKeys", String.join(",", tag.keySet())));
            }
            steps.add(Json.obj("set_block", Json.obj("pos", rel, "block", spec)));
        }
        int blocks = steps.size();
        boolean useSteps = mode.equals("steps") || (mode.equals("auto") && blocks <= maxStepBlocks);
        JsonObject summary = new JsonObject();
        counts.forEach(summary::addProperty);
        JsonObject out = Json.obj("blocks", blocks, "floor", floor ? floorBlock : null, "blockEntities", blockEntities, "summary", summary);
        if (useSteps) {
            out.addProperty("mode", "steps");
            out.add("arenaSize", Json.pos(size.getX(), size.getY() + yShift, size.getZ()));
            out.add("steps", steps);
            return out;
        }

        String name = Json.requireStr(p, "name");
        Identifier id = Identifier.tryParse(name);
        if (id == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Nome de estrutura inválido: " + name + " (use namespace:caminho)");
        StructureTemplate template = server.getStructureManager().getOrCreate(id);
        // O piso entra na estrutura (y = 0 da arena); ar é registrado, então colocar a estrutura limpa a área.
        template.fillFromWorld(level, min, size, false, List.of());
        CompoundTag tag = template.save(new CompoundTag());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed(tag, bytes);
        } catch (IOException e) {
            throw new RpcException(ErrorCode.INTERNAL_ERROR, "Falha ao serializar a estrutura: " + e.getMessage());
        }
        out.addProperty("mode", "structure");
        out.addProperty("structure", id.toString());
        out.add("arenaSize", Json.pos(size.getX(), size.getY(), size.getZ()));
        out.addProperty("nbtBase64", Base64.getEncoder().encodeToString(bytes.toByteArray()));
        return out;
    }

    /** Pré-carrega as .nbt de {@code -Dcraftai.structures} (<ns>/<caminho>.nbt) no gerenciador de estruturas. */
    static int loadFromDisk(MinecraftServer server) {
        String dir = System.getProperty(PROP_DIR, "");
        if (dir.isBlank()) return 0;
        Path root = Path.of(dir);
        if (!Files.isDirectory(root)) return 0;
        int n = 0;
        try (var walk = Files.walk(root)) {
            for (Path f : walk.filter(x -> x.toString().endsWith(".nbt")).toList()) {
                Path rel = root.relativize(f);
                if (rel.getNameCount() < 2) continue;
                String ns = rel.getName(0).toString();
                String path = rel.subpath(1, rel.getNameCount()).toString().replace('\\', '/').replaceAll("\\.nbt$", "");
                Identifier id = Identifier.tryParse(ns + ":" + path);
                if (id == null) {
                    CraftAIBridge.LOGGER.warn("[CraftAI] Estrutura com nome inválido ignorada: {}", f);
                    continue;
                }
                try {
                    CompoundTag tag = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
                    server.getStructureManager().getOrCreate(id).load(server.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
                    n++;
                } catch (IOException | RuntimeException e) {
                    CraftAIBridge.LOGGER.error("[CraftAI] Falha ao carregar estrutura {}: {}", f, e.toString());
                }
            }
        } catch (IOException e) {
            CraftAIBridge.LOGGER.error("[CraftAI] Falha ao ler estruturas em {}", root, e);
        }
        if (n > 0) CraftAIBridge.LOGGER.info("[CraftAI] {} estrutura(s) de arena carregada(s) de {}", n, root);
        return n;
    }

    /** Registra (ou substitui) no gerenciador uma estrutura recebida em Base64 (gzip NBT), sem reiniciar. */
    static JsonElement load(MinecraftServer server, JsonObject p) {
        Identifier id = Identifier.tryParse(Json.requireStr(p, "name"));
        if (id == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Nome de estrutura inválido.");
        try {
            CompoundTag tag = NbtIo.readCompressed(new java.io.ByteArrayInputStream(Base64.getDecoder().decode(Json.requireStr(p, "nbtBase64"))),
                    NbtAccounter.unlimitedHeap());
            server.getStructureManager().getOrCreate(id).load(server.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
            return Json.obj("loaded", id.toString());
        } catch (IOException e) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "NBT inválido: " + e.getMessage());
        }
    }
}
