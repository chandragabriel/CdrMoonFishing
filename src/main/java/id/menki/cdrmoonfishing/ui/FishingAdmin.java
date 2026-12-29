package id.menki.cdrmoonfishing.ui;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.storage.AtomicYaml;
import id.menki.cdrmoonfishing.tournament.TournamentMode;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;

public final class FishingAdmin implements CommandExecutor, Listener {
    private static final String ADMIN = "cdrmoonfishing.admin";
    private final CdrMoonFishing plugin;
    private record Card(ItemStack item, Consumer<Boolean> click) {}
    static final class Menu implements InventoryHolder {
        final Map<Integer,Consumer<Boolean>> actions = new HashMap<>();
        final UUID owner;
        final boolean admin;
        Inventory inventory;
        Menu(Player player, boolean admin) { owner = player.getUniqueId(); this.admin = admin; }
        @Override public Inventory getInventory() { return inventory; }
    }

    public FishingAdmin(CdrMoonFishing plugin) { this.plugin = plugin; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = command.getName().equalsIgnoreCase("fishadmin");
        if (admin && !sender.hasPermission(ADMIN)) return true;
        if (sender instanceof Player p) show(p, admin ? "Admin Memancing" : "Misi Nelayan", 0);
        else sender.sendMessage("Menu hanya untuk pemain. Gunakan /fishdoctor di konsol.");
        return true;
    }

    @EventHandler public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        var top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Menu menu)) return;
        boolean cancelled = e.isCancelled();
        e.setCancelled(true);
        if (cancelled || !(e.getWhoClicked() instanceof Player p) || !menu.owner.equals(p.getUniqueId())) return;
        if (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) return;
        Consumer<Boolean> action = menu.actions.get(e.getRawSlot());
        if (action == null) return;
        boolean right = e.isRightClick();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != menu) return;
            if (menu.admin && !p.hasPermission(ADMIN)) { p.closeInventory(); return; }
            try { action.accept(right); }
            catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Menu memancing", ex);
                p.sendMessage("§cPerubahan gagal. Periksa konsol.");
                p.closeInventory();
            }
        });
    }

    private Card card(Material type, String name, Consumer<Boolean> action, String... lines) {
        var lore = Arrays.stream(lines).map(s -> (Component) Component.text(s,FishingTheme.MUTED)).toList();
        return new Card(FishingTheme.button(type,name,FishingTheme.GOLD,lore),action);
    }

    private void put(Menu menu, int slot, Card card) {
        menu.inventory.setItem(slot, card.item);
        if (card.click != null) menu.actions.put(slot,card.click);
    }

    private Menu create(Player p, String title, boolean admin) {
        Menu menu = new Menu(p,admin);
        menu.inventory = plugin.gui().create(p,menu,54,title,"rows6");
        return menu;
    }

    private void confirm(Player p, String title, Runnable apply, Runnable back) {
        Menu m = create(p,"Konfirmasi",true);
        put(m,21,card(Material.LIME_DYE,"Terapkan",r -> { apply.run(); back.run(); },title));
        put(m,23,card(Material.RED_DYE,"Batal",r -> back.run()));
        p.openInventory(m.inventory);
    }

    private void save(Player p, String file, Map<String,Object> changes) {
        File target = new File(plugin.getDataFolder(),file);
        var yaml = AtomicYaml.read(target);
        changes.forEach(yaml::set);
        try { AtomicYaml.write(target,yaml.saveToString()); }
        catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
        switch (file) {
            case "fish.yml" -> plugin.getFishRegistry().reload();
            case "contracts.yml" -> plugin.getContractManager().reload();
            default -> { plugin.reloadConfig(); plugin.refreshRules(); }
        }
        plugin.getLogger().info(p.getName() + " updated " + file + " " + changes);
        p.sendMessage("§aPengaturan tersimpan.");
    }

    private void show(Player p, String view, int page) {
        boolean publicMenu = view.equals("Misi Nelayan");
        if (!publicMenu && !p.hasPermission(ADMIN)) return;
        List<Card> cards = new ArrayList<>();
        Runnable back = () -> show(p,view,page);
        var config = plugin.getConfig();
        switch (view) {
            case "Admin Memancing" -> {
                String[] names = {"Daftar Ikan","Joran dan Umpan","Harga Pasar","Turnamen","Kontrak Harian","World","Pengaturan","Statistik Pemain"};
                Material[] types = {Material.COD,Material.FISHING_ROD,Material.EMERALD,Material.GOLDEN_HELMET,
                        Material.WRITABLE_BOOK,Material.GRASS_BLOCK,Material.COMPARATOR,Material.PLAYER_HEAD};
                for (int i=0; i<names.length; i++) {
                    String name = names[i];
                    cards.add(card(types[i],name,r -> show(p,name,0),"Klik untuk mengelola"));
                }
                cards.add(card(Material.CLOCK,"Muat Ulang",r -> { plugin.reloadPlugin(); back.run(); p.sendMessage("§aKonfigurasi dimuat ulang."); }));
            }
            case "Misi Nelayan" -> {
                var data = plugin.getPlayerStatsManager().fishingProgress(p.getUniqueId());
                String profession = plugin.progress().profession(p);
                cards.add(card(Material.FISHING_ROD,"XP nelayan • " + data.getLong("fisher.xp"),null,
                        "Profesi RP • " + (profession.isEmpty() ? "Tidak tersedia" : profession), "XP nelayan tersimpan di CdrMoonFishing"));
                for (var g : plugin.progress().goals()) cards.add(card(Material.BOOK,g.name(),null,g.lines(data).toArray(String[]::new)));
            }
            case "Daftar Ikan", "Harga Pasar" -> {
                boolean price = view.equals("Harga Pasar");
                for (var f : plugin.getFishRegistry().definitions().values()) {
                    double old = price ? f.basePricePerKg() : f.chance();
                    String path = "fish." + f.id() + (price ? ".base-price-per-kg" : ".chance");
                    String label = price ? "Harga/kg" : "Bobot peluang";
                    cards.add(card(f.material(), f.displayName(), right -> {
                        double next = Math.max(0,Math.round((old + (right ? -1 : 1))*100.0)/100.0);
                        confirm(p, f.id()+" • "+old+" → "+next, () -> {
                            var live = plugin.getFishRegistry().get(f.id());
                            if (live == null || (price ? live.basePricePerKg() : live.chance()) != old) {
                                p.sendMessage("§cData berubah. Coba lagi."); return;
                            }
                            save(p,"fish.yml",Map.of(path,next));
                        },back);
                    }, f.id() + " • " + f.rarity().displayName(),label + " • " + old,"Kiri +1 • Kanan -1","Nilai nol menonaktifkan " + (price ? "penjualan" : "kemunculan")));
                }
            }
            case "Joran dan Umpan" -> {
                for (var rod : plugin.getRodRegistry().tiers())
                    cards.add(card(Material.FISHING_ROD,rod.displayName(),r -> recipients(p,rod.id(),true,0,back),"Min XP " + rod.minXp(),"Klik untuk beri ke pemain"));
                for (var bait : plugin.getBaitRegistry().definitions().values())
                    cards.add(card(bait.material(),bait.displayName(),r -> recipients(p,bait.id(),false,0,back),"Klik untuk beri 1 umpan"));
            }
            case "World" -> {
                var rules = plugin.worlds();
                boolean allowlist = rules.mode().equalsIgnoreCase("WHITELIST");
                String next = allowlist ? "BLACKLIST" : "WHITELIST";
                cards.add(card(Material.COMPASS,rules.mode(),r -> confirm(p,"Ganti mode ke "+next,() ->
                        save(p,"config.yml",Map.of("worlds.mode",next)),back),
                        "Klik untuk beralih ke "+next,"Whitelist kosong memblokir semua world"));
                for (World world : Bukkit.getWorlds()) {
                    String name = world.getName();
                    boolean active = rules.allows(name);
                    cards.add(card(active ? Material.GRASS_BLOCK : Material.BARRIER,name,r ->
                        confirm(p,(active ? "Blokir " : "Izinkan ")+name,() -> {
                            if (!plugin.worlds().equals(rules)) { p.sendMessage("§cDaftar world berubah."); return; }
                            var yes = new ArrayList<>(rules.enabled());
                            var no = new ArrayList<>(rules.disabled());
                            yes.removeIf(name::equalsIgnoreCase);
                            no.removeIf(name::equalsIgnoreCase);
                            if (active) no.add(name); else yes.add(name);
                            save(p,"config.yml",Map.of("worlds.enabled",yes,"worlds.disabled",no));
                        },back), active ? "Aktif • klik untuk blokir" : "Nonaktif • klik untuk izinkan"));
                }
            }
            case "Turnamen" -> {
                var t = plugin.getTournamentManager();
                if (!t.isActive()) {
                    for (TournamentMode mode : TournamentMode.values()) for (int mins : new int[]{15,30,60})
                        cards.add(card(Material.CLOCK,mode.displayName()+" • "+mins+" menit",r ->
                            confirm(p,"Mulai "+mode.displayName()+" "+mins+" menit",() -> {
                                if (!t.start(mins,mode)) p.sendMessage("§cGagal memulai turnamen.");
                            },back),"Mulai turnamen"));
                } else {
                    long started = t.startedAt();
                    for (boolean pay : new boolean[]{true,false}) {
                        String label = pay ? "Akhiri dan bayar hadiah" : "Batalkan tanpa hadiah";
                        cards.add(card(pay ? Material.GOLD_INGOT : Material.BARRIER,label,r -> confirm(p,label,() -> {
                            if (started != t.startedAt() || !(pay ? t.stopWithRewards() : t.cancel()))
                                p.sendMessage("§cTurnamen berubah atau penyimpanan gagal.");
                        },back),"Peserta " + t.participantCount(), "Sisa " + t.remainingMillis()/1000 + " detik"));
                    }
                }
            }
            case "Kontrak Harian" -> {
                for (var c : plugin.getContractManager().todayContracts()) {
                    cards.add(card(Material.WRITABLE_BOOK,c.displayName(),right -> {
                        double next = Math.max(1,c.target()+(right ? -1 : 1));
                        confirm(p,"Target "+c.id()+" → "+next,() -> {
                            if (!plugin.getContractManager().todayContracts().contains(c)) {
                                p.sendMessage("§cKontrak berubah."); return;
                            }
                            String key = "contracts."+c.id()+".";
                            Map<String,Object> changes = new HashMap<>();
                            changes.put(key+"target",next);
                            String desc = c.description();
                            if (desc.startsWith("Tangkap ") && c.target() == (int)c.target()) {
                                String text = desc.replaceFirst("^(Tangkap (?:ikan dengan total berat )?)"+(int)c.target()+"(?= )",
                                        "$1" + ((int)next));
                                if (!text.equals(desc)) changes.put(key+"description",text);
                            }
                            save(p,"contracts.yml",changes);
                        },back);
                    }, c.id()+" • "+c.progressMode()+" "+c.target(), plugin.getContractManager().rewardSummary(c),
                            "Kiri +1 • Kanan -1","Cek deskripsi jika memakai teks custom"));
                }
            }
            case "Pengaturan" -> {
                String[] keys = {"fisher.enabled","quests.enabled","quests.betonquest","economy.enabled",
                        "economy.market.featured-enabled","gui.custom-icons","gui.custom-background"};
                String[] labels = {"XP nelayan","Misi Nelayan","Event BetonQuest","Pasar Ikan","Ikan Unggulan","Ikon custom","Latar custom"};
                for (int i=0;i<keys.length;i++) {
                    String key = keys[i], name = labels[i];
                    boolean on = config.getBoolean(key);
                    cards.add(card(on ? Material.LIME_DYE : Material.GRAY_DYE,name,r ->
                            confirm(p,(on ? "Nonaktifkan " : "Aktifkan ")+name,() ->
                                    save(p,"config.yml",Map.of(key,!on)),back),on ? "Aktif" : "Nonaktif"));
                }
                String next = switch (plugin.gui().mode()) { case "AUTO" -> "VANILLA"; case "VANILLA" -> "CUSTOM"; default -> "AUTO"; };
                cards.add(card(Material.ITEM_FRAME,"GUI • "+plugin.gui().mode(),r -> confirm(p,"GUI → "+next,
                        () -> save(p,"config.yml",Map.of("gui.mode",next)),back),"Ubah ke "+next));
            }
            case "Statistik Pemain" -> {
                for (Player target : Bukkit.getOnlinePlayers()) {
                    var stats = plugin.getPlayerStatsManager().snapshot(target);
                    long xp = plugin.getPlayerStatsManager().fishingProgress(target.getUniqueId()).getLong("fisher.xp");
                    cards.add(card(Material.PLAYER_HEAD,target.getName(),null,"Ikan " + stats.totalCatches(),
                            "Terbesar " + stats.biggestWeight() + " kg","Spesies "+stats.discoveredSpecies(),"XP nelayan "+xp));
                }
            }
            default -> throw new IllegalArgumentException(view);
        }
        Runnable previous = publicMenu ? () -> plugin.getFishingUiManager().openHub(p)
                : view.equals("Admin Memancing") ? p::closeInventory : () -> show(p,"Admin Memancing",0);
        render(p,view,cards,page,!publicMenu,previous,i -> show(p,view,i));
    }

    private void recipients(Player p,String id,boolean rod,int page,Runnable back) {
        List<Card> cards = new ArrayList<>();
        for (Player target : Bukkit.getOnlinePlayers()) {
            cards.add(card(Material.PLAYER_HEAD,target.getName(),r -> confirm(p,"Beri "+id+" ke "+target.getName(),() -> {
                if (!target.isOnline()) { p.sendMessage("§cPemain offline."); return; }
                ItemStack item = rod ? plugin.getRodManager().createRod(id)
                        : plugin.getBaitRegistry().createItem(plugin.getBaitRegistry().get(id),1);
                if (item == null || target.getInventory().firstEmpty() < 0) {
                    p.sendMessage("§cItem tidak tersedia atau inventory penuh."); return;
                }
                target.getInventory().addItem(item);
                target.sendMessage("§6Kamu menerima " + id);
                plugin.getLogger().info(p.getName()+" gave "+id+" to "+target.getUniqueId());
            },back),"Beri " + id));
        }
        render(p,"Pilih Penerima",cards,page,true,back,i -> recipients(p,id,rod,i,back));
    }

    private void render(Player p,String title,List<Card> cards,int page,boolean admin,Runnable back,Consumer<Integer> move) {
        int last = Math.max(0,(cards.size()-1)/28);
        int current = Math.min(page,last);
        Menu menu = create(p,title+(last > 0 ? " "+(current+1)+"/"+(last+1) : ""),admin);
        for (int i=0; i<28 && current*28+i<cards.size(); i++) {
            int slot = title.equals("Admin Memancing") ? 11+i/3*9+i%3*2 : 10+i/7*9+i%7;
            put(menu,slot,cards.get(current*28+i));
        }
        if (current>0) put(menu,45,card(Material.ARROW,"Sebelumnya",r -> move.accept(current-1)));
        if (current<last) put(menu,53,card(Material.ARROW,"Berikutnya",r -> move.accept(current+1)));
        put(menu,49,card(Material.OAK_DOOR,title.equals("Admin Memancing") ? "Tutup" : "Kembali",r -> back.run()));
        p.openInventory(menu.inventory);
    }
}
