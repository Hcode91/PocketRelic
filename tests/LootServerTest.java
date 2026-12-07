import io.github.hcode91.pocketouya.bridge.LootServer;
import java.util.*;

/** Host tests for the Forsaken Planet stand-in server (bridge LootServer). */
public final class LootServerTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static Map<String, String> f(String... kv) { Map<String, String> m = new HashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]); return m; }
    static String field(String xml, String tag) { int a = xml.indexOf("<" + tag + ">"), b = xml.indexOf("</" + tag + ">"); return a < 0 || b < 0 ? null : xml.substring(a + tag.length() + 2, b); }

    public static void main(String[] args) {
        // URLs and forms as the game sends them.
        check("guestlogin".equals(LootServer.service("https://lootnetworking.com/guestlogin.php")), "service name");
        check(LootServer.service("https://lootentertainment.com/legal2/") == null && LootServer.service(null) == null, "other hosts untouched");
        check(LootServer.service("https://lootnetworking.com/../x.php") == null, "odd paths untouched");
        Map<String, String> form = LootServer.form("buildType=Ouya&platform=Android&act=%7B%22xp%22%3A5%7D&user=A+B".getBytes());
        check("{\"xp\":5}".equals(form.get("act")) && "A B".equals(form.get("user")), "form decoding: " + form);

        LootServer s = new LootServer(null);
        String login = s.handle("guestlogin", f());
        check("0".equals(field(login, "ResponseCode")) && LootServer.SESSION.equals(field(login, "Session")), "guest login OK");

        // Starter loadout: one equipped item for every slot the game reads at spawn.
        String loadout = s.handle("playerloadout", f());
        for (String asset : new String[]{"charpimento", "ufopimentoblue", "gunsufo_singleguns", "hatnone", "turret_1_guns", "specweaponmissile_lv1", "specweaponmine_lv1", "specweaponshield_lv1", "specweaponregen_lv1"})
            check(loadout.contains("<AssetPath>" + asset + "</AssetPath>"), "starter " + asset);
        check("250".equals(field(loadout, "Money")) && "0".equals(field(loadout, "Level")), "starting coins and level");

        // Buying: coins only, refused when short.
        String bought = s.handle("purchase", f("itemid", "102"));
        check("0".equals(field(bought, "ResponseCode")) && "50".equals(field(bought, "coins")), "bought for 200: " + field(bought, "coins"));
        String refused = s.handle("purchasemultipleitems", f("itmlst", "{\"items\":[{\"id\":2,\"qty\":1,\"mode\":\"l\"}]}"));
        check("-4".equals(field(refused, "ResponseCode")), "not enough coins");
        check(s.handle("androidmarketpurchase", f()).contains("<ResponseCode>-1</ResponseCode>"), "no real-money purchases");

        // Equipping replaces the item of the same type.
        s.handle("updateloadout", f("itm", "{\"Pimento Blue\":{\"id\":101,\"eqp\":0},\"Pimento Green\":{\"id\":102,\"eqp\":1}}"));
        loadout = s.handle("playerloadout", f());
        check(loadout.contains("<Id>102</Id><Name>Pimento Green</Name><Type>1</Type><AssetPath>ufopimentogreen</AssetPath><PowerRating>10</PowerRating><Count>1</Count><Equip>1</Equip>"), "green equipped");
        check(loadout.contains("<AssetPath>ufopimentoblue</AssetPath><PowerRating>10</PowerRating><Count>1</Count><Equip>0</Equip>"), "blue unequipped");

        // End of match: XP, the game's guest coin formula, single-player progress.
        String end = s.handle("endofmatch", f("act", "{\"w\":0,\"m\":2,\"pm\":1,\"vf\":\"1\",\"xp\":450}"));
        check("450".equals(field(end, "exp")) && "3".equals(field(end, "xpLevel")) && "2".equals(field(end, "map")), "match end: " + end);
        check(end.contains("<Type>7000</Type><Qty>55</Qty>"), "reward 10 + 450 / 10");
        s.handle("endofmatch", f("act", "{\"w\":0,\"m\":1,\"pm\":1,\"xp\":0}"));
        check("2".equals(field(s.handle("playerloadout", f()), "Map")), "progress never goes back");
        s.handle("endofmatch", f("act", "{\"w\":1,\"m\":5,\"pm\":0,\"xp\":0}"));
        check("0".equals(field(s.handle("playerloadout", f()), "World")), "multiplayer doesn't move story progress");

        // Consumables count down and disappear.
        s.handle("purchase", f("itemid", "1001"));
        check(s.handle("playerloadout", f()).contains("<AssetPath>consumablefastermaster</AssetPath>"), "consumable owned");
        s.handle("consume", f("itemid", "1001"));
        check(!s.handle("playerloadout", f()).contains("consumablefastermaster"), "consumable used up");

        // Accounts: the name sticks; a guest's XP carries over.
        s.handle("createviaguestsession", f("user", "Bob", "email", "bob@example.com", "act", "{\"xp\":9000}"));
        check("Bob".equals(field(s.handle("login", f("email", "other@example.com")), "Username")), "name kept");
        check("9000".equals(field(s.handle("playerloadout", f()), "Exp")), "guest XP kept");

        // Saved and loaded unchanged; a damaged save falls back to a fresh profile.
        Properties saved = s.profile().save();
        check(LootServer.Profile.load(saved).save().equals(saved), "profile round trip");
        Properties broken = new Properties(); broken.setProperty("coins", "x"); broken.setProperty("item.1", "1,0");
        String fresh = new LootServer(LootServer.Profile.load(broken)).handle("playerloadout", f());
        check(fresh.contains("<AssetPath>charpimento</AssetPath><PowerRating>10</PowerRating><Count>1</Count><Equip>1</Equip>"), "slots re-equipped after a bad save");

        // Every answer escapes text.
        s.handle("createuser", f("user", "<b>&"));
        check(s.handle("guestlogin", f()).contains("<Username>&lt;b&gt;&amp;</Username>"), "escaped");
        System.out.println("LootServerTest passed");
    }
}
