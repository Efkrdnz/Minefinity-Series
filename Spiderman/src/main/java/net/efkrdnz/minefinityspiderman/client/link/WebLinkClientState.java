package net.efkrdnz.minefinityspiderman.client.link;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.efkrdnz.minefinityspiderman.link.WebAnchor;
import net.efkrdnz.minefinityspiderman.link.WebAnchorContext;
import net.efkrdnz.minefinityspiderman.link.WebCollisionSource;
import net.efkrdnz.minefinityspiderman.link.WebGrounding;
import net.efkrdnz.minefinityspiderman.link.WebRope;
import net.efkrdnz.minefinityspiderman.network.WebLinkSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebLinkClientState {
    private static final Map<Integer, WebLinkClientState.ClientLine> LINES = new LinkedHashMap<>();
    private static final WebAnchorContext CONTEXT = new WebAnchorContext() {
        @Override
        public Entity entity(int entityId) {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level == null ? null : minecraft.level.getEntity(entityId);
        }

        @Override
        public Vec3 webPoint(int lineId, double t) {
            WebLinkClientState.ClientLine line = WebLinkClientState.LINES.get(lineId);
            return line != null && line.rope != null ? line.rope.sample(t) : null;
        }
    };

    static {
        WebCollisionSource.setClientProvider(WebLinkClientState::collidableRopes);
    }

    private static final WebGrounding.Lookup GROUNDING = new WebGrounding.Lookup() {
        @Override
        public WebAnchor start(int lineId) {
            WebLinkClientState.ClientLine line = WebLinkClientState.LINES.get(lineId);
            return line == null ? null : line.start;
        }

        @Override
        public WebAnchor end(int lineId) {
            WebLinkClientState.ClientLine line = WebLinkClientState.LINES.get(lineId);
            return line == null ? null : line.end;
        }
    };

    private WebLinkClientState() {
    }

    private static List<WebRope> collidableRopes(Level level, AABB box) {
        if (LINES.isEmpty()) {
            return List.of();
        }

        List<WebRope> ropes = new ArrayList<>();

        for (WebLinkClientState.ClientLine line : LINES.values()) {
            if (line.rope != null
                && line.rope.isSettled()
                && WebGrounding.isWalkable(line.start, line.end, GROUNDING)
                && WebCollisionSource.bounds(line.rope).intersects(box)) {
                ropes.add(line.rope);
            }
        }

        return ropes;
    }

    public static void bootstrap() {
    }

    public static void accept(WebLinkSyncPayload payload) {
        if (!payload.active()) {
            LINES.remove(payload.lineId());
        } else {
            LINES.put(payload.lineId(), new WebLinkClientState.ClientLine(payload.start(), payload.end(), payload.restLength(), payload.symbiote()));
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            LINES.clear();
        } else {
            LINES.values().removeIf(line -> !line.simulate());
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        LINES.clear();
    }

    public static List<WebLinkClientState.Strung> ropes() {
        List<WebLinkClientState.Strung> ropes = new ArrayList<>(LINES.size());

        for (WebLinkClientState.ClientLine line : LINES.values()) {
            if (line.rope != null) {
                ropes.add(new WebLinkClientState.Strung(line.rope, line.symbiote));
            }
        }

        return ropes;
    }

    public static boolean isEmpty() {
        return LINES.isEmpty();
    }

    private static final class ClientLine {
        private final WebAnchor start;
        private final WebAnchor end;
        private final double restLength;
        private final boolean symbiote;
        private WebRope rope;

        private ClientLine(WebAnchor start, WebAnchor end, double restLength, boolean symbiote) {
            this.start = start;
            this.end = end;
            this.restLength = restLength;
            this.symbiote = symbiote;
        }

        private boolean simulate() {
            Vec3 startPoint = this.start.position(WebLinkClientState.CONTEXT);
            Vec3 endPoint = this.end.position(WebLinkClientState.CONTEXT);
            if (startPoint != null && endPoint != null) {
                if (this.rope == null) {
                    this.rope = new WebRope(startPoint, endPoint, this.restLength);
                }

                this.rope.simulate(startPoint, endPoint, this.restLength);
                return true;
            } else {
                return false;
            }
        }
    }

    public record Strung(WebRope rope, boolean symbiote) {
    }
}
