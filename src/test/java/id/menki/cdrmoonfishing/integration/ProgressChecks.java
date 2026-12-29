package id.menki.cdrmoonfishing.integration;

import id.menki.cdrmoonfishing.fishing.WorldRules;
import id.menki.cdrmoonfishing.integration.FisherProgress.Goal;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import static id.menki.cdrmoonfishing.model.FishRarity.*;

public final class ProgressChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        var data = new YamlConfiguration();
        check(WorldRules.read(data).allows("lobby"));
        data.set("worlds.disabled",List.of("lobby"));
        check(!WorldRules.read(data).allows("LoBBY"));
        data.set("worlds.mode","WHITELIST");
        check(!WorldRules.read(data).allows("world"));
        data.set("worlds.enabled",List.of("lobby","world"));
        check(WorldRules.read(data).allows("WORLD"));
        check(!WorldRules.read(data).allows("lobby"));
        check(!WorldRules.read(data).allows("other"));
        data.set("worlds.mode","invalid");
        check(!WorldRules.read(data).allows("world"));

        Goal goal = Goal.parse(Map.of("id","test","species","carp","min-rarity","rare","min-kg",1,
                "count",2,"total-kg",4.5,"event","fishing.finish"));
        check(!goal.advance(data,"carp",COMMON,4));
        check(!goal.advance(data,"cod",RARE,4));
        check(!goal.advance(data,"carp",EPIC,0.5));
        check(!goal.advance(data,"carp",RARE,1));
        check(data.getInt(goal.path()+"count")==1);
        check(!goal.advance(data,"carp",EPIC,1.5));
        check(goal.advance(data,"Carp",LEGENDARY,2));
        var saved = new YamlConfiguration();
        saved.loadFromString(data.saveToString());
        check(!goal.advance(saved,"carp",RARE,8));
        check(saved.getInt(goal.path()+"count")==3);
        for (var bad : List.of(Map.of("id","test","count","0"),Map.of("id","test","total-kg","NaN"),
                Map.of("id","a.b","count","1"),Map.of("id","test","count","1","event","wrong command"))) {
            try { Goal.parse(bad); throw new AssertionError("Invalid goal accepted"); }
            catch (IllegalArgumentException expected) { check(true); }
        }
        UUID uid = UUID.randomUUID();
        check(FisherProgress.claim(data,uid));
        check(!FisherProgress.claim(data,uid));
        saved.loadFromString(data.saveToString());
        check(!FisherProgress.claim(saved,uid));
        for (int n=0;n<50;n++) FisherProgress.claim(saved,UUID.randomUUID());
        check(saved.getStringList("fisher.recent").size()==32);
        check(FisherProgress.xp(8,1,2.5)==11);
        check(FisherProgress.xp(8,1,Double.NaN)==0);
        check(FisherProgress.xp(8,1,-1)==0);
        check(FisherProgress.xp(-3,-1,5)==0);
        check(FisherProgress.xp(1e10,1,5)==1000000);
        check(FisherProgress.eligible(List.of("Farmer"),"farmer"));
        check(!FisherProgress.eligible(List.of("farmer"),""));
        check(!FisherProgress.eligible(List.of("farmer"),"merchant"));
        check(FisherProgress.queryProfile(new Provider(uid,"ASSIGNED"),uid).equals("farmer"));
        check(FisherProgress.queryProfile(new Provider(uid,"UNASSIGNED"),uid).isBlank());
        check(FisherProgress.queryProfile(new Provider(uid,"MISSING"),uid).isBlank());
        System.out.println("PASS "+checks+" RC5 checks");
    }

    public record Provider(UUID id,String state) {
        public Map<String,String> aruApiBridgeV1(Map<String,String> args) {
            if (!"vephilim.professions".equals(args.get("capability")) || !"1".equals(args.get("major"))
                    || !"1".equals(args.get("protocol"))) throw new AssertionError();
            if (args.get("action").equals("probe")) return Map.of("status",state.equals("MISSING") ? "MISSING_CAPABILITY" : "OK");
            if (state.equals("MISSING") || !"profile".equals(args.get("data.operation"))
                    || !id.toString().equals(args.get("data.uuid")) || !args.get("action").equals("call")) throw new AssertionError();
            return Map.of("status","OK","data.state",state,"data.profession","farmer");
        }
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("RC5 check " + (checks+1));
        checks++;
    }
}
