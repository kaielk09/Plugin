package pl.code321.playercheatsstats.gui;

import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import pl.code321.playercheatsstats.model.Category;
import pl.code321.playercheatsstats.model.ProfileData;

import java.util.*;

class Menu implements InventoryHolder {
    record View(Tab tab, int page, Category filter, boolean oldestFirst, int mode, long evidenceId) {
        static View of(Tab tab) {
            return new View(tab, 0, null, false, 0, 0);
        }

        View page(int value) {
            return new View(tab, value, filter, oldestFirst, mode, evidenceId);
        }
    }

    final UUID target;
    ProfileData data;
    View view = View.of(Tab.OVERVIEW);
    final Deque<View> back = new ArrayDeque<>();
    final Map<Integer, java.util.function.Consumer<ClickType>> actions = new HashMap<>();
    Inventory inventory;
    long lastClick;
    boolean busy;
    // Temporary AI result shown below the paper button; cleared after ten seconds.
    String aiResultMaterial;
    String aiResultTitle;
    java.util.List<String> aiResultLore = java.util.List.of();
    long aiResultToken;

    Menu(UUID target, ProfileData data) {
        this.target = target;
        this.data = data;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}