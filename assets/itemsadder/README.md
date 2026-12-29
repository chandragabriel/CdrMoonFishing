# VephilimFishing — GUI Assets RC4

## Pemasangan RC4
- Backup folder contents dan gabungkan folder contents di ZIP ke plugins/ItemsAdder/.
- Jika sudah memakai paket RC3 lengkap, cukup tambahkan configs/fishing_backgrounds.yml
  dan textures/font/gui/ di dalam namespace vephilim_fishing. Pertahankan modifikasi lokal.
- Buat ulang pack dengan /iazip, lalu masuk kembali dan terima pack.
- Coba /fish, /fishdex dan /fishing gui. Untuk memaksa tampilan biasa gunakan
  /fishing gui vanilla. Kembalikan dengan /fishing gui auto.
- Untuk beberapa pack, isi gui.pack-id di config.yml CdrMoonFishing dengan UUID
  pack ItemsAdder yang dikirim server. Hindari UUID acak atau UUID pemain.
- Latar 176 px untuk posisi slot standar Java. Periksa posisi pada klien asli.
  Jika bergeser, gunakan gui.custom-background: false lalu /fishing reload.


Target: Minecraft Java Edition 1.21.11, ItemsAdder 4.0.13+ (choose a release explicitly compatible with your server version).
Namespace: vephilim_fishing

## Installation
1. Back up your existing ItemsAdder contents folder.
2. Extract this ZIP. Copy the entire contents/vephilim_fishing directory into plugins/ItemsAdder/contents/.
   Final config: plugins/ItemsAdder/contents/vephilim_fishing/configs/gui_icons.yml
   Final textures: plugins/ItemsAdder/contents/vephilim_fishing/textures/item/*.png
   If this namespace already exists, merge the files and verify there are no duplicate item IDs.
3. From the server console or as an authorized admin, run /iazip to regenerate the resource pack.
   If your setup requires it, reload resource-pack hosting/cache and reconnect with the new pack accepted.
4. Verify an icon with /iaget vephilim_fishing:fishdex. Verify each of the ten item IDs below.
5. Use these CustomStack IDs in VephilimFishing GUI slots; cancel inventory clicks and drags
   in the plugin where appropriate. This content pack does not enforce menu restrictions.
   It defines no recipes, abilities, custom behaviors or gameplay functions.

## Item IDs
- vephilim_fishing:fishdex
- vephilim_fishing:rod
- vephilim_fishing:contracts
- vephilim_fishing:profile
- vephilim_fishing:market
- vephilim_fishing:tournament
- vephilim_fishing:leaderboard
- vephilim_fishing:bait
- vephilim_fishing:milestones
- vephilim_fishing:supply

## Java integration example
```java
import dev.lone.itemsadder.api.CustomStack;
import org.bukkit.inventory.ItemStack;

CustomStack icon = CustomStack.getInstance("vephilim_fishing:fishdex");
if (icon != null) {
    ItemStack stack = icon.getItemStack().clone();
    // Place stack in your GUI inventory slot.
}
```
Resolve icons after ItemsAdderLoadDataEvent fires; handle null and refresh caches after ItemsAdder reloads.

## Technical notes
- Uses the modern graphics.texture property (ItemsAdder 4.0.13+, Minecraft 1.21.4+).
  ItemsAdder automatically generates the model using its default PAPER base material.
- 10 unique, separate 64 × 64 true RGBA textures with hard pixel edges; original pixel artwork.
- Preview.png is a reference contact sheet, not a resource-pack texture.
- No fixed model IDs required. No gameplay mechanics defined.
- Offline validation performed: exact IDs, YAML parse, PNG dimensions and RGBA transparency.
- Live validation with the server's exact ItemsAdder build/resource-pack pipeline is still required.

Official reference:
https://wiki.itemsadder.com/adding-content/items/modern-items-creation/
https://wiki.itemsadder.com/developers/java-api/examples/
