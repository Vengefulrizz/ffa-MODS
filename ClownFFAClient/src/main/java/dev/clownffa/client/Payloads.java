package dev.clownffa.client;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Network messages shared with the ClownVerify server plugin. The byte layout must match ClownVerify.java. */
public final class Payloads {

    private Payloads() {
    }

    /** Client -> server, "clownffa:hello": tells the server this player runs the mod (gives the checkmark). */
    public record Hello(String version) implements CustomPayload {
        public static final Id<Hello> ID = new Id<>(Identifier.of("clownffa", "hello"));
        public static final PacketCodec<RegistryByteBuf, Hello> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, Hello::version, Hello::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /**
     * Server -> client, "clownffa:class": the player's class for the HUD.
     * name is empty when the player has no class. charge is 0..1 while charging the ultimate, -1 otherwise.
     */
    public record ClassState(String name, int color, String ability, int cooldownTotalMs, int cooldownLeftMs,
                             float charge) implements CustomPayload {
        public static final Id<ClassState> ID = new Id<>(Identifier.of("clownffa", "class"));
        public static final PacketCodec<RegistryByteBuf, ClassState> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, ClassState::name,
                PacketCodecs.INTEGER, ClassState::color,
                PacketCodecs.STRING, ClassState::ability,
                PacketCodecs.INTEGER, ClassState::cooldownTotalMs,
                PacketCodecs.INTEGER, ClassState::cooldownLeftMs,
                PacketCodecs.FLOAT, ClassState::charge,
                ClassState::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Server -> client, "clownffa:players": class of every nearby player, for the class auras. */
    public record Players(List<Entry> entries) implements CustomPayload {
        public record Entry(UUID id, String classId, int primary, int accent, float charge) {
        }

        public static final Id<Players> ID = new Id<>(Identifier.of("clownffa", "players"));
        public static final PacketCodec<RegistryByteBuf, Players> CODEC = PacketCodec.of(Players::write, Players::read);

        private void write(RegistryByteBuf buf) {
            buf.writeVarInt(entries.size());
            for (Entry e : entries) {
                buf.writeUuid(e.id());
                buf.writeString(e.classId());
                buf.writeInt(e.primary());
                buf.writeInt(e.accent());
                buf.writeFloat(e.charge());
            }
        }

        private static Players read(RegistryByteBuf buf) {
            int n = Math.min(buf.readVarInt(), 512);
            List<Entry> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                list.add(new Entry(buf.readUuid(), buf.readString(), buf.readInt(), buf.readInt(), buf.readFloat()));
            }
            return new Players(list);
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Server -> client, "clownffa:cast": someone nearby just cast their ability. */
    public record Cast(UUID id, String classId, int primary, int accent, double x, double y, double z)
            implements CustomPayload {
        public static final Id<Cast> ID = new Id<>(Identifier.of("clownffa", "cast"));
        public static final PacketCodec<RegistryByteBuf, Cast> CODEC = PacketCodec.of(Cast::write, Cast::read);

        private void write(RegistryByteBuf buf) {
            buf.writeUuid(id);
            buf.writeString(classId);
            buf.writeInt(primary);
            buf.writeInt(accent);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
        }

        private static Cast read(RegistryByteBuf buf) {
            return new Cast(buf.readUuid(), buf.readString(), buf.readInt(), buf.readInt(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
