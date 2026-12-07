package io.github.hcode91.pocketouya.bridge;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A stand-in for LOOT Entertainment's account server (lootnetworking.com, shut down), for
 * Forsaken Planet. The game asks it to log in, for the store, for the player's loadout and for
 * end-of-match results; every answer is XML with a ResponseCode (0 = OK) plus named fields, read by
 * the game's LoginResponse / StoreResponse / LoadoutResponse / MatchEndResponse classes.
 *
 * One player profile lives on the phone: name, coins, XP, single-player progress and the items
 * owned and equipped. The original item list and prices lived on LOOT's server and are lost, so
 * this catalogue is built from the gear the game ships (its Resources) with made-up coin prices
 * and level requirements. Matches pay coins with the game's own guest formula (10 + score / 10);
 * nothing can be bought with real money. Pure Java: the Android side is LootNetworking.
 */
public final class LootServer {
    public static final String SESSION = "pocketrelic-local";
    static final String MOTD = "Playing offline with PocketRelic. LOOT's servers are gone, so your progress, coins and gear are kept on this phone.";
    static final int TYPE_CONSUMABLE = 10, REWARD_TYPE = 7000;

    /** XP needed for each level, as the game's own guest table (LocalPlayerData). */
    static final int[] LEVEL_XP = {0, 50, 200, 400, 800, 1250, 1800, 2150, 3200, 4050, 5000, 5100, 5500, 6400, 8000, 10500, 14100, 19000, 25400, 33500, 43500,
        43650, 44250, 45600, 48000, 51750, 57150, 64200, 73800, 85950, 100950, 101150, 101950, 103750, 106950, 111950, 119150, 128550, 141350, 157550, 177550,
        177750, 178550, 180550, 183550, 188550, 195750, 205550, 218350, 234550, 259550};

    static final class Item {
        final int id, type, cost, minLevel, power; final String asset, name; final boolean consumable, starter;
        Item(int id, int type, String asset, String name, int cost, int minLevel, int power, boolean consumable, boolean starter) {
            this.id = id; this.type = type; this.asset = asset; this.name = name; this.cost = cost; this.minLevel = minLevel; this.power = power; this.consumable = consumable; this.starter = starter;
        }
    }

    static final List<Item> CATALOGUE = new ArrayList<>();
    static final Map<Integer, Item> BY_ID = new HashMap<>();
    private static int next;
    private static void type(int t) { next = t * 100; }
    private static void add(String asset, String name, int cost, int level, int power) { add(asset, name, cost, level, power, false, false); }
    private static void add(String asset, String name, int cost, int level, int power, boolean consumable, boolean starter) {
        Item i = new Item(++next, next / 100, asset, name, cost, level, power, consumable, starter);
        CATALOGUE.add(i); BY_ID.put(i.id, i);
    }
    static {
        type(0); // characters
        add("charpimento", "Pimento", 0, 0, 10, false, true);
        add("chargherkin", "Gherkin", 300, 2, 12); add("charpickle", "Pickle", 600, 4, 14); add("charcornichon", "Cornichon", 900, 6, 16);
        add("charpikalilly", "Pikalilly", 1200, 8, 18); add("charcornichonpshome", "Cornichon Home", 1500, 9, 18); add("charbigdill", "Big Dill", 1800, 10, 20);
        add("charmagnetar", "Magnetar", 3000, 15, 25);
        type(1); // UFOs
        add("ufopimentoblue", "Pimento Blue", 0, 0, 10, false, true);
        add("ufopimentogreen", "Pimento Green", 200, 1, 10); add("ufopimentored", "Pimento Red", 200, 1, 10); add("ufopimentoorange", "Pimento Orange", 200, 1, 10);
        add("ufopimentopink", "Pimento Pink", 200, 1, 10); add("ufoburger", "Burger", 600, 3, 12); add("ufodoughnut", "Doughnut", 600, 3, 12);
        add("ufopimentosilver", "Pimento Silver", 800, 5, 13); add("ufocow", "Cow", 900, 5, 13); add("ufohawaii", "Hawaii", 900, 5, 13);
        add("ufokoop", "Koop", 1200, 7, 14); add("ufofabulous", "Fabulous", 1200, 7, 14); add("ufopshome", "Home", 1200, 7, 14);
        add("ufopimentogold", "Pimento Gold", 1500, 10, 16); add("ufomagnetargreen", "Magnetar Green", 1500, 10, 16); add("ufomagnetarblue", "Magnetar Blue", 1500, 10, 16);
        add("ufomagnetarwhite", "Magnetar White", 1500, 10, 16); add("ufomagnetarsilver", "Magnetar Silver", 2500, 15, 18);
        add("ufomagnetargold", "Magnetar Gold", 3500, 20, 20); add("ufomagnetargto", "Magnetar GTO", 5000, 25, 22);
        type(2); // guns
        add("gunsufo_singleguns", "Single Guns", 0, 0, 10, false, true);
        add("gunsufo_quadguns", "Quad Guns", 400, 2, 12); add("gunspimentodual", "Pimento Dual", 600, 3, 13); add("guns_4gatling", "4 Gatling", 800, 5, 14);
        add("gunspshomedual", "Home Dual", 900, 5, 14); add("gunscow", "Cow Guns", 900, 5, 14); add("guns_6gatling", "6 Gatling", 1400, 9, 16);
        add("guns_6gatling_blk", "6 Gatling Black", 1600, 10, 17); add("gunsmagnetar", "Magnetar Guns", 1800, 12, 18); add("gunquad_magnetar", "Magnetar Quad", 2200, 13, 19);
        add("guns_8gatling", "8 Gatling", 2500, 14, 20); add("gunsmagnetarsilver", "Magnetar Silver Guns", 3000, 17, 21);
        add("gunsmagnetargold", "Magnetar Gold Guns", 4000, 21, 22); add("gunsmagnetargto", "Magnetar GTO Guns", 5500, 26, 24);
        type(3); // hats
        add("hatnone", "No Hat", 0, 0, 0, false, true);
        String[][] hats = {{"hatbeanie", "Beanie"}, {"hattrucker", "Trucker"}, {"hathard", "Hard Hat"}, {"hatfez", "Fez"}, {"hatchef", "Chef"}, {"hat_cook", "Cook"},
            {"hatfedora", "Fedora"}, {"hattop", "Top Hat"}, {"hatnavy", "Navy"}, {"hatranger", "Ranger"}, {"hatmissy", "Missy"}, {"hatpancake", "Pancake"},
            {"hatwaffle", "Waffle"}, {"haticebag", "Ice Bag"}, {"hatplunger", "Plunger"}, {"hatdeliveryman", "Delivery Man"}, {"hatdoorman", "Doorman"},
            {"hatsombrero", "Sombrero"}, {"hattengallon", "Ten Gallon"}, {"hatcolonial", "Colonial"}, {"hatrussian", "Russian"}, {"hatviking", "Viking"},
            {"hataxe", "Axe"}, {"hatadmiral", "Admiral"}, {"hat_gasmask", "Gas Mask"}, {"hatbrainslug", "Brain Slug"},
            {"hat_chikkin", "Chikkin"}, {"hat_cook_pshome", "Home Cook"}, {"hatking", "King"}};
        int h = 0;
        for (String[] hat : hats) {
            add(hat[0], hat[1], 150 + 50 * (h / 3), h / 3, 2 + h / 6); h++;
        }
        type(4); // turrets
        add("turret_1_guns", "Turret", 0, 0, 10, false, true);
        add("turret_1_guns_ex", "Turret EX", 300, 2, 11); add("turret_2_guns", "Twin Turret", 500, 4, 12); add("turret_2_guns_ex", "Twin Turret EX", 700, 6, 13);
        add("turret_4_guns", "Quad Turret", 900, 8, 14); add("turret_4_guns_ex", "Quad Turret EX", 1200, 10, 15); add("turret_4_gatling", "Gatling Turret", 1500, 12, 16);
        add("turret_4_gatling_ex", "Gatling Turret EX", 1900, 14, 17); add("turret_6_gatling", "6 Gatling Turret", 2400, 17, 18);
        add("turret_6_gatling_ex", "6 Gatling Turret EX", 3000, 20, 19); add("turret_8_gatling", "8 Gatling Turret", 3800, 24, 20);
        add("turret_8_gatling_ex", "8 Gatling Turret EX", 4800, 28, 22);
        String[][] specials = {{"missile", "Missile"}, {"mine", "Mine"}, {"shield", "Shield"}};
        int[][] tiers = {{0, 0}, {500, 4}, {1200, 9}, {2500, 15}, {4500, 22}};
        for (int s = 0; s < specials.length; s++) {
            type(5 + s); // 5 missile, 6 mine, 7 shield
            for (int lv = 1; lv <= 5; lv++) add("specweapon" + specials[s][0] + "_lv" + lv, specials[s][1] + " Lv " + lv, tiers[lv - 1][0], tiers[lv - 1][1], 8 + 3 * lv, false, lv == 1);
        }
        type(9); // regen
        add("specweaponregen_lv1", "Regen Lv 1", 0, 0, 11, false, true); add("specweaponregen_lv2", "Regen Lv 2", 900, 7, 14); add("specweaponregen_lv3", "Regen Lv 3", 2500, 15, 17);
        type(10); // consumables, one use each
        add("consumablefastermaster", "Faster Master", 50, 1, 0, true, false); add("consumablemegafield", "Megafield", 75, 3, 0, true, false);
        add("consumablemrmeaty", "Mr. Meaty", 100, 5, 0, true, false); add("consumablesupermegafield", "Super Megafield", 150, 8, 0, true, false);
    }

    /** The saved player. Stored as Properties text (see LootNetworking). */
    public static final class Profile {
        String name = "PLAYER", email = "";
        int coins = 250, xp, world, map;
        boolean named;
        final Map<Integer, int[]> items = new TreeMap<>(); // id -> {count, equipped}

        public Profile() {
            for (Item i : CATALOGUE) if (i.starter) items.put(i.id, new int[]{1, 1});
        }

        public Properties save() {
            Properties p = new Properties();
            p.setProperty("name", name); p.setProperty("email", email); p.setProperty("named", String.valueOf(named));
            p.setProperty("coins", String.valueOf(coins)); p.setProperty("xp", String.valueOf(xp));
            p.setProperty("world", String.valueOf(world)); p.setProperty("map", String.valueOf(map));
            for (Map.Entry<Integer, int[]> e : items.entrySet()) p.setProperty("item." + e.getKey(), e.getValue()[0] + "," + e.getValue()[1]);
            return p;
        }

        public static Profile load(Properties p) {
            Profile r = new Profile();
            if (p == null || p.getProperty("coins") == null) return r;
            r.name = p.getProperty("name", r.name); r.email = p.getProperty("email", ""); r.named = Boolean.parseBoolean(p.getProperty("named", "false"));
            r.coins = num(p.getProperty("coins"), r.coins); r.xp = num(p.getProperty("xp"), 0);
            r.world = num(p.getProperty("world"), 0); r.map = num(p.getProperty("map"), 0);
            for (String key : p.stringPropertyNames()) {
                if (!key.startsWith("item.")) continue;
                int id = num(key.substring(5), -1); String[] v = p.getProperty(key).split(",");
                if (BY_ID.containsKey(id) && v.length == 2) r.items.put(id, new int[]{num(v[0], 0), num(v[1], 0)});
            }
            r.ensureEquipped();
            return r;
        }

        /** Every gear slot the game reads at spawn (types 0-7 and 9) needs one equipped item. */
        void ensureEquipped() {
            for (int type = 0; type <= 9; type++) {
                if (type == 8) continue;
                boolean found = false;
                for (Map.Entry<Integer, int[]> e : items.entrySet()) if (BY_ID.get(e.getKey()).type == type && e.getValue()[1] == 1 && e.getValue()[0] > 0) found = true;
                if (found) continue;
                for (Item i : CATALOGUE) if (i.type == type && i.starter) items.put(i.id, new int[]{1, 1});
            }
        }

        int level() {
            int level = 0;
            for (int l = 0; l < LEVEL_XP.length; l++) if (xp >= LEVEL_XP[l]) level = l;
            return level;
        }
    }

    private final Profile profile;
    private boolean changed;

    public LootServer(Profile profile) { this.profile = profile == null ? new Profile() : profile; }
    public Profile profile() { return profile; }
    /** Whether the last request changed the profile (so it needs saving). */
    public boolean changed() { return changed; }

    /** Answers one request: {@code service} is the PHP page name, {@code form} the posted fields. */
    public synchronized String handle(String service, Map<String, String> form) {
        changed = false;
        if (form == null) form = Collections.emptyMap();
        switch (service == null ? "" : service) {
            case "guestlogin": return login(null);
            case "login": return login(form.get("email"));
            case "createuser": case "createviaguestsession": case "fbcreatequick": case "fbcreateandlink": case "amznidcreateandlink":
                return create(form);
            case "fbvalidatelogin": case "fbloginandlink": case "amznidvalidatelogin": case "amznidloginandlink":
                return login(null);
            case "store": return store();
            case "inventory": return inventory();
            case "playerloadout": return loadout();
            case "recommendeditemslist": return ok().append("<Items></Items><Count>0</Count>").append(session()).append(end()).toString();
            case "purchase": return purchase(Collections.singletonList(new int[]{num(form.get("itemid"), -1), 1}));
            case "purchasemultipleitems": return purchase(cart(form.get("itmlst")));
            case "updateloadout": return updateLoadout(form.get("itm"));
            case "consume": return consume(num(form.get("itemid"), -1));
            case "endofmatch": return endOfMatch(form.get("act"));
            case "gameversion": return ok().append("<Version>").append(esc("0.93.2.2")).append("</Version>").append(end()).toString();
            case "androidmarketpurchase": case "amzniaprequest": case "amznigprequest": case "ouyamarketpurchase":
                return error(-1, "Buying with real money is not available offline.");
            case "validatereferralcode":
                return error(-1, "Referral codes are not available offline.");
            default: return ok().append(session()).append(end()).toString();
        }
    }

    private static StringBuilder ok() { return new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response><ResponseCode>0</ResponseCode><ResponseMessage>OK</ResponseMessage>"); }
    private static String end() { return "</Response>"; }
    private static String session() { return "<Session>" + SESSION + "</Session>"; }
    static String error(int code, String message) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response><ResponseCode>" + code + "</ResponseCode><ResponseMessage>" + esc(message) + "</ResponseMessage>" + session() + end();
    }

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '<') b.append("&lt;"); else if (c == '>') b.append("&gt;"); else if (c == '&') b.append("&amp;");
            else if (c == '"') b.append("&quot;"); else if (c < 0x20 && c != '\n' && c != '\t') b.append(' '); else b.append(c);
        }
        return b.toString();
    }

    private static String tag(String name, Object value) { return "<" + name + ">" + esc(String.valueOf(value)) + "</" + name + ">"; }

    private String login(String email) {
        if (email != null && !email.trim().isEmpty() && !profile.named) {
            String n = email.trim(); int at = n.indexOf('@');
            profile.name = clip(at > 0 ? n.substring(0, at) : n); profile.email = n; profile.named = true; changed = true;
        }
        return ok().append(session()).append(tag("UserId", 1)).append(tag("UserEmail", profile.email)).append(tag("Username", profile.name))
            .append(tag("MOTD", MOTD)).append(end()).toString();
    }

    private String create(Map<String, String> form) {
        String user = form.get("user");
        if (user != null && !user.trim().isEmpty()) { profile.name = clip(user.trim()); profile.named = true; changed = true; }
        String email = form.get("email");
        if (email != null && !email.trim().isEmpty()) { profile.email = email.trim(); changed = true; }
        // A guest who makes an account keeps the XP earned as a guest this session.
        int guestXp = Math.max(0, number(form.get("act"), "xp"));
        if (guestXp > profile.xp) { profile.xp = guestXp; changed = true; }
        return login(null);
    }

    private static String clip(String s) { return s.length() > 24 ? s.substring(0, 24) : s; }

    private StringBuilder item(StringBuilder b, Item i, boolean store) {
        b.append(store ? "<Item>" : "<InvItem>").append(tag("Id", i.id)).append(tag("Name", i.name)).append(tag("Type", i.type)).append(tag("AssetPath", i.asset))
            .append(tag("PowerRating", i.power));
        if (store) {
            b.append(tag("MinLevel", i.minLevel)).append(tag("Cost", i.cost)).append(tag("Credit", 0)).append(tag("Desc", describe(i)))
                .append(tag("Count", 0)).append(tag("Consumable", i.consumable ? 1 : 0)).append(tag("Premium", 0)).append("</Item>");
        } else {
            int[] owned = profile.items.get(i.id);
            b.append(tag("Count", owned[0])).append(tag("Equip", owned[1])).append(tag("Category", i.type)).append("</InvItem>");
        }
        return b;
    }

    private static String describe(Item i) {
        if (i.consumable) return "One use. Equip it before a match.";
        if (i.minLevel > 0) return i.name + ". Needs level " + i.minLevel + ".";
        return i.name + ".";
    }

    private String store() {
        StringBuilder b = ok().append("<Items>");
        for (Item i : CATALOGUE) item(b, i, true);
        return b.append("</Items><Bundles></Bundles>").append(tag("coins", profile.coins)).append(session()).append(end()).toString();
    }

    private String inventory() {
        StringBuilder b = ok().append("<Items>");
        for (Integer id : profile.items.keySet()) item(b, BY_ID.get(id), true);
        return b.append("</Items>").append(tag("coins", profile.coins)).append(session()).append(end()).toString();
    }

    private String loadout() {
        profile.ensureEquipped();
        int level = profile.level();
        StringBuilder b = ok().append(tag("Id", 1)).append(tag("Name", profile.name)).append(tag("Money", profile.coins)).append(tag("Credit", 0))
            .append(tag("World", profile.world)).append(tag("Map", profile.map)).append(tag("Exp", profile.xp)).append(tag("Level", level))
            .append(tag("ExpLow", LEVEL_XP[level])).append(tag("ExpHigh", LEVEL_XP[Math.min(level + 1, LEVEL_XP.length - 1)]))
            .append(session()).append(tag("ReferralCode", "")).append(tag("ReferredBy", "")).append("<InvItems>");
        for (Integer id : profile.items.keySet()) item(b, BY_ID.get(id), false);
        return b.append("</InvItems>").append(end()).toString();
    }

    private String purchase(List<int[]> cart) {
        // The game itself decides what is locked (it allows buying a few levels ahead).
        int total = 0;
        if (cart.isEmpty()) return error(-1, "Nothing to buy.");
        for (int[] c : cart) {
            Item i = BY_ID.get(c[0]);
            if (i == null) return error(-1, "That item isn't in the offline store.");
            int[] owned = profile.items.get(i.id);
            if (!i.consumable && owned != null && owned[0] > 0) continue;
            total += i.cost * Math.max(1, c[1]);
        }
        if (total > profile.coins) return error(-4, "Not enough coins. Win matches to earn more.");
        profile.coins -= total;
        for (int[] c : cart) {
            Item i = BY_ID.get(c[0]);
            int[] owned = profile.items.get(i.id);
            if (owned == null) profile.items.put(i.id, new int[]{i.consumable ? Math.max(1, c[1]) : 1, 0});
            else if (i.consumable) owned[0] += Math.max(1, c[1]);
            else owned[0] = 1;
        }
        changed = true;
        return store();
    }

    static List<int[]> cart(String json) {
        List<int[]> out = new ArrayList<>();
        if (json == null) return out;
        Matcher m = Pattern.compile("\\{([^{}]*)\\}").matcher(json);
        while (m.find()) {
            int id = number(m.group(1), "id"), qty = number(m.group(1), "qty");
            if (id >= 0) out.add(new int[]{id, Math.max(1, qty)});
        }
        return out;
    }

    private String updateLoadout(String json) {
        if (json != null) {
            Matcher m = Pattern.compile("\\{([^{}]*)\\}").matcher(json);
            Map<Integer, Integer> wanted = new HashMap<>();
            while (m.find()) {
                int id = number(m.group(1), "id"), eqp = number(m.group(1), "eqp");
                if (profile.items.containsKey(id) && eqp >= 0) wanted.put(id, eqp == 1 ? 1 : 0);
            }
            // One item of each gear type at most (consumables, type 10, may all be equipped):
            // what the game just equipped wins over what was equipped before.
            for (Map.Entry<Integer, Integer> e : wanted.entrySet()) {
                int type = BY_ID.get(e.getKey()).type;
                if (e.getValue() == 1 && type < TYPE_CONSUMABLE)
                    for (Map.Entry<Integer, int[]> o : profile.items.entrySet()) if (BY_ID.get(o.getKey()).type == type) o.getValue()[1] = 0;
            }
            for (Map.Entry<Integer, Integer> e : wanted.entrySet()) {
                int type = BY_ID.get(e.getKey()).type;
                if (e.getValue() == 0 || type >= TYPE_CONSUMABLE) profile.items.get(e.getKey())[1] = e.getValue();
            }
            for (Map.Entry<Integer, Integer> e : wanted.entrySet()) if (e.getValue() == 1) profile.items.get(e.getKey())[1] = 1;
            for (int type = 0; type < TYPE_CONSUMABLE; type++) {
                int keep = -1;
                for (Map.Entry<Integer, int[]> e : profile.items.entrySet()) {
                    if (BY_ID.get(e.getKey()).type != type || e.getValue()[1] != 1) continue;
                    if (keep >= 0) e.getValue()[1] = 0; else keep = e.getKey();
                }
            }
            profile.ensureEquipped();
            changed = true;
        }
        return ok().append(session()).append(end()).toString();
    }

    private String consume(int id) {
        int[] owned = profile.items.get(id);
        if (owned != null && BY_ID.get(id).consumable && owned[0] > 0) {
            owned[0]--;
            if (owned[0] == 0) profile.items.remove(id);
            changed = true;
        }
        return ok().append(session()).append(end()).toString();
    }

    private String endOfMatch(String act) {
        int earned = Math.max(0, number(act, "xp"));
        int reward = 10 + earned / 10;
        profile.xp += earned; profile.coins += reward;
        if (number(act, "pm") == 1) {
            int w = number(act, "w"), m = number(act, "m");
            if (w > profile.world) { profile.world = w; profile.map = Math.max(0, m); }
            else if (w == profile.world && m > profile.map) profile.map = m;
        }
        changed = true;
        int level = profile.level();
        return ok().append(tag("exp", profile.xp)).append(tag("xpLevel", level)).append(tag("world", profile.world)).append(tag("map", profile.map))
            .append(tag("remainingPoints", Math.max(0, LEVEL_XP[Math.min(level + 1, LEVEL_XP.length - 1)] - profile.xp)))
            .append(tag("expLow", LEVEL_XP[level])).append(tag("expHigh", LEVEL_XP[Math.min(level + 1, LEVEL_XP.length - 1)]))
            .append("<UnlockedItems><Item>").append(tag("Id", 0)).append(tag("Name", "Coins")).append(tag("Type", REWARD_TYPE)).append(tag("Qty", reward)).append("</Item></UnlockedItems>")
            .append("<levelRewards></levelRewards>").append(session()).append(end()).toString();
    }

    /** A number field from the game's small JSON objects ({"xp":120,"w":0,...}); -1 if absent. */
    static int number(String json, String key) {
        if (json == null) return -1;
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"?(-?[0-9]+)(?:\\.[0-9]+)?").matcher(json);
        return m.find() ? num(m.group(1), -1) : -1;
    }

    static int num(String s, int fallback) {
        if (s == null) return fallback;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    /** Parses an application/x-www-form-urlencoded body (what Unity's WWWForm sends). */
    public static Map<String, String> form(byte[] body) {
        Map<String, String> out = new HashMap<>();
        if (body == null) return out;
        String text = new String(body, java.nio.charset.StandardCharsets.ISO_8859_1);
        for (String pair : text.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq), v = eq < 0 ? "" : pair.substring(eq + 1);
            try {
                out.put(java.net.URLDecoder.decode(k, "UTF-8"), java.net.URLDecoder.decode(v, "UTF-8"));
            } catch (Exception e) {
                out.put(k, v);
            }
        }
        return out;
    }

    /** The service name of a lootnetworking.com URL ("guestlogin" for .../guestlogin.php), or null. */
    public static String service(String url) {
        if (url == null) return null;
        String u = url.toLowerCase(Locale.ROOT);
        String host = null;
        for (String p : new String[]{"https://lootnetworking.com/", "http://lootnetworking.com/", "https://www.lootnetworking.com/", "http://www.lootnetworking.com/"})
            if (u.startsWith(p)) host = p;
        if (host == null) return null;
        String rest = url.substring(host.length());
        int q = rest.indexOf('?'); if (q >= 0) rest = rest.substring(0, q);
        if (rest.endsWith(".php")) rest = rest.substring(0, rest.length() - 4);
        return rest.matches("[A-Za-z0-9_]+") ? rest.toLowerCase(Locale.ROOT) : null;
    }
}
