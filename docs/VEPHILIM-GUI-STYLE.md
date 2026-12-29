# Vephilim GUI visual standard

This standard applies to subsequent Vephilim plugins. The Fishing asset pack is
the visual reference, not a requirement to reuse fishing-specific objects in
unrelated modules.

![Approved fishing icon reference](../assets/itemsadder/Preview.png)

## Palette

- Charcoal `#191B20` and dark slate `#292C32`: quiet surfaces.
- Muted antique gold `#C8AE7B`: headings, primary menu icon highlights.
- Ivory `#E8E2D6`: readable text and subtle icon highlights.
- Muted gray `#A1A7A7`: secondary info and lore.
- Optional bronze and pale desaturated slate blue for small accents.
- Red/green reserved for meaningful error, danger, availability and completion
  states. Preserve rarity colors only when they communicate gameplay information.

## Inventory layout

- Center the main status/heading card; use symmetric, aligned category slots.
- Use simple monochromatic dark glass frames or restrained background.
- Avoid multicolor borders, decorative gradients, repeated badges and busy empty slots.
- Keep descriptions contextual and concise. Use vanilla arrows for back and
  pagination; maintain predictable positions on child menus.
- Do not rely solely on color to communicate states.

## Icon assets

- Original medieval/dark fantasy 2D pixel artwork, hard edges, recognizable
  silhouettes. Default texture size 64x64 RGBA, transparent backgrounds and
  consistent margins.
- Limit the palette and avoid text embedded into icons, excessive glow, neon or
  rainbow. Verify readability at the 16px inventory display size.
- Each module has its own ItemsAdder namespace and explicit stable icon IDs.
  Keep vanilla fallback items and do not force the resource pack merely to
  access menus.

## Integration

- Keep decorative resources outside the plugin JAR where practical.
- Protect menu items from inventory click, drag, number-key and shift-click.
- Use the same visual vocabulary across player and admin menus without copying
  the actual fishing icons into other modules.
- Verify in-game with the target Paper/ItemsAdder versions and resource pack.
