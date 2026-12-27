package id.menki.cdrmoonfishing.ui;

import java.util.UUID;
import static id.menki.cdrmoonfishing.ui.GuiPolicy.*;

public final class GuiChecks {
    private static int checks;

    public static void main(String[] args) {
        String loaded = "SUCCESSFULLY_LOADED";
        for (String mode : new String[]{"AUTO", "custom"}) {
            check(choose(mode,true,false,loaded,false,true,true,true).equals(new GuiPolicy(true,true)));
            check(choose(mode,true,false,loaded,false,true,false,true).equals(new GuiPolicy(false,true)));
            check(choose(mode,true,false,loaded,false,true,true,false).equals(new GuiPolicy(true,false)));
            check(choose(mode,false,false,loaded,false,false,true,true).equals(VANILLA));
            check(choose(mode,true,true,loaded,false,false,true,true).equals(VANILLA));
            check(choose(mode,true,false,null,false,true,true,true).equals(VANILLA));
            check(choose(mode,true,false,null,true,false,true,true).equals(VANILLA));
            for (String status : new String[]{"DECLINED","FAILED_DOWNLOAD","ACCEPTED","DOWNLOADED",
                    "INVALID_URL","FAILED_RELOAD","DISCARDED","UNKNOWN"}) {
                check(choose(mode,true,false,status,false,false,true,true).equals(VANILLA));
            }
        }
        check(choose("VANILLA",true,false,loaded,false,false,true,true).equals(VANILLA));
        check(choose("typo",true,false,loaded,false,false,true,true).equals(VANILLA));
        check(choose("CUSTOM",true,false,null,false,false,true,true).background());
        check(!choose("AUTO",true,false,null,false,false,true,true).background());
        UUID id = UUID.randomUUID();
        check(accepts("",id));
        check(accepts(id.toString(),id));
        check(!accepts(UUID.randomUUID().toString(),id));
        check(!accepts("invalid",id));
        check(GuiPresentation.texturedTitle("", "Hub") == null);
        check(GuiPresentation.texturedTitle("missing:gui", "Hub") == null);
        var title = GuiPresentation.texturedTitle(FakeImage.class, "valid", "Hub");
        check(title instanceof net.kyori.adventure.text.TextComponent text && text.content().equals("[-8]G[-169]"));
        check(GuiPresentation.texturedTitle(FakeImage.class, "missing", "Hub") == null);
        check(GuiPresentation.texturedTitle(FakeImage.class, "empty", "Hub") == null);
        check(GuiPresentation.texturedTitle(FakeImage.class, "broken", "Hub") == null);
        System.out.println("PASS " + checks + " GUI checks");
    }

    public static final class FakeImage {
        private final String id;
        public FakeImage(String id) { this.id = id; }
        public boolean exists() { return !id.equals("missing"); }
        public String getString() {
            if (id.equals("broken")) throw new IllegalStateException("reload");
            return id.equals("empty") ? "" : "G";
        }
        public static String applyPixelsOffsetToString(String value, int offset) {
            return "[" + offset + "]" + value;
        }
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError("GUI check " + (checks + 1));
        checks++;
    }
}
