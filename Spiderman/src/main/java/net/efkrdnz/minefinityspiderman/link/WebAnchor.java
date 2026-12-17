package net.efkrdnz.minefinityspiderman.link;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public sealed interface WebAnchor permits WebAnchor.OnBlock, WebAnchor.OnEntity, WebAnchor.OnWeb {
    Vec3 position(WebAnchorContext var1);

    boolean isFixed();

    void write(FriendlyByteBuf var1);

    static WebAnchor read(FriendlyByteBuf buffer) {
        return switch (buffer.readUnsignedByte()) {
            case 1 -> new WebAnchor.OnEntity(buffer.readVarInt(), readVec(buffer));
            case 2 -> new WebAnchor.OnWeb(buffer.readVarInt(), buffer.readDouble());
            default -> new WebAnchor.OnBlock(readVec(buffer));
        };
    }

    private static void writeVec(FriendlyByteBuf buffer, Vec3 vec) {
        buffer.writeDouble(vec.x);
        buffer.writeDouble(vec.y);
        buffer.writeDouble(vec.z);
    }

    private static Vec3 readVec(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    record OnBlock(Vec3 point) implements WebAnchor {
        @Override
        public Vec3 position(WebAnchorContext context) {
            return this.point;
        }

        @Override
        public boolean isFixed() {
            return true;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeByte(0);
            WebAnchor.writeVec(buffer, this.point);
        }
    }

    record OnEntity(int entityId, Vec3 offset) implements WebAnchor {
        @Override
        public Vec3 position(WebAnchorContext context) {
            Entity entity = context.entity(this.entityId);
            return entity != null && entity.isAlive() ? entity.position().add(this.offset) : null;
        }

        @Override
        public boolean isFixed() {
            return false;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeByte(1);
            buffer.writeVarInt(this.entityId);
            WebAnchor.writeVec(buffer, this.offset);
        }
    }

    record OnWeb(int lineId, double t) implements WebAnchor {
        @Override
        public Vec3 position(WebAnchorContext context) {
            return context.webPoint(this.lineId, this.t);
        }

        @Override
        public boolean isFixed() {
            return false;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeByte(2);
            buffer.writeVarInt(this.lineId);
            buffer.writeDouble(this.t);
        }
    }
}
