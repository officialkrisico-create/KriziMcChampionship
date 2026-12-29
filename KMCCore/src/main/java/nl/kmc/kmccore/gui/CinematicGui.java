package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import org.bukkit.Material;

/**
 * Cinematic manager — lists saved camera routes; click to preview, or toggle
 * delete-mode to remove one. (Recording new routes stays on {@code /kmccamera},
 * since you fly to each waypoint position.)
 */
public final class CinematicGui extends Gui {

    private final KMCCore plugin;
    private boolean deleteMode = false;

    public CinematicGui(KMCCore plugin) {
        super(t("&1&lCinematics"), 6);
        this.plugin = plugin;
        render();
    }

    private void render() {
        inventory.clear();
        clearActions();

        set(4, item(Material.MOJANG_BANNER_PATTERN, t("&6&lCamera-routes"),
                t("&7Klik op een route om te previewen."),
                t("&7Nieuwe routes maak je met &e/kmccamera create")));

        // Delete-mode toggle.
        button(8, item(deleteMode ? Material.REDSTONE_BLOCK : Material.BARRIER,
                deleteMode ? t("&c&lVerwijder-modus AAN") : t("&7Verwijder-modus uit"),
                t("&7Klik om te wisselen."),
                deleteMode ? t("&cKlik op een route om hem te verwijderen!") : t("&7In deze modus preview je routes.")),
                p -> { deleteMode = !deleteMode; render(); p.updateInventory(); });

        int slot = 18;
        var routes = plugin.getCinematicManager().getAllRoutes();
        if (routes.isEmpty()) {
            set(22, item(Material.GRAY_DYE, t("&7Geen routes"),
                    t("&8Maak er een met /kmccamera create <naam>")));
        }
        for (CameraRoute r : routes) {
            if (slot >= 53) break;
            button(slot, item(Material.ENDER_EYE,
                    (deleteMode ? "&c" : "&e") + "&l" + r.getId(),
                    "&7" + r.getDescription(),
                    t("&7Waypoints: &f{0} &7• &f{1}s", r.size(), (r.totalTicks() / 20)),
                    deleteMode ? t("&cKlik om te VERWIJDEREN") : t("&aKlik om te previewen")),
                    p -> {
                        if (deleteMode) {
                            plugin.getCinematicManager().deleteRoute(r.getId());
                            p.sendMessage(t("§c[Cinematic] Route §e{0}§c verwijderd.", r.getId()));
                            render(); p.updateInventory();
                        } else {
                            p.closeInventory();
                            plugin.getCinematicManager().previewRoute(r, p,
                                    () -> p.sendMessage(t("§a[Cinematic] Preview klaar.")));
                        }
                    });
            slot++;
            if (slot % 9 == 8) slot += 1;
        }

        button(49, item(Material.LIME_DYE, t("&a&lHerlaad routes"),
                t("&7Herlaadt cameras.yml van schijf.")),
                p -> { plugin.getCinematicManager().reload(); render(); p.updateInventory();
                       p.sendMessage(t("§a[Cinematic] Routes herladen.")); });

        fillEmpty();
    }
}
