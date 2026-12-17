package net.efkrdnz.minefinityspiderman.link;

public final class WebGrounding {
    private static final int MAX_DEPTH = 8;

    private WebGrounding() {
    }

    public static boolean isWalkable(WebAnchor start, WebAnchor end, WebGrounding.Lookup lookup) {
        return isGrounded(start, lookup, 8) && isGrounded(end, lookup, 8);
    }

    private static boolean isGrounded(WebAnchor anchor, WebGrounding.Lookup lookup, int depth) {
        if (anchor instanceof WebAnchor.OnBlock) {
            return true;
        } else if (depth > 0 && anchor instanceof WebAnchor.OnWeb onWeb) {
            WebAnchor parentStart = lookup.start(onWeb.lineId());
            WebAnchor parentEnd = lookup.end(onWeb.lineId());
            return parentStart != null && parentEnd != null ? isGrounded(parentStart, lookup, depth - 1) && isGrounded(parentEnd, lookup, depth - 1) : false;
        } else {
            return false;
        }
    }

    public interface Lookup {
        WebAnchor start(int var1);

        WebAnchor end(int var1);
    }
}
