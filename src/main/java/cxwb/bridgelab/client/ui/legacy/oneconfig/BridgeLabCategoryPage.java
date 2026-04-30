package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Legacy/reference OneConfig category page retained for fallback support.
 */
final class BridgeLabCategoryPage extends ModConfigPage {

    private static final String TRAINING = "Training";
    private static final String ACTIONS = "Practice Actions";
    private static final String REVIEWS = "Session Review";
    private static final String DEVELOPER = "Developer";
    private static final String HUD = "BridgeLab HUD";
    private static final String PRESETS = "BridgeLab Presets";

    private static final String[] MAIN_CATEGORIES = {TRAINING, ACTIONS, REVIEWS, DEVELOPER};

    private BridgeLabCategoryPage(String title, OptionPage page, String[] categories, String[] subcategories) {
        super(filterPage(title, page, categories, subcategories), true);
        if (title != null && !title.trim().isEmpty()) {
            setTitle(title);
        }
    }

    static BridgeLabCategoryPage bridgeLab(OptionPage page) {
        return new BridgeLabCategoryPage("BridgeLab", page, MAIN_CATEGORIES, null);
    }

    static BridgeLabCategoryPage hud(OptionPage page) {
        return new BridgeLabCategoryPage("HUD", page, new String[]{HUD}, new String[]{"Live HUD"});
    }

    static BridgeLabCategoryPage presets(OptionPage page) {
        return new BridgeLabCategoryPage("Presets", page, new String[]{PRESETS}, new String[]{"Guide", "Profiles"});
    }

    static BridgeLabCategoryPage themes(OptionPage page) {
        return new BridgeLabCategoryPage("Appearance", page, new String[]{PRESETS}, new String[]{"Appearance"});
    }

    private static OptionPage filterPage(String title, OptionPage source, String[] categories, String[] subcategories) {
        if (source == null) {
            return null;
        }

        OptionPage filtered = new OptionPage(title == null ? source.name : title, source.mod);
        Set<String> allowedCategories = asSet(categories);
        Set<String> allowedSubcategories = asSet(subcategories);

        for (Map.Entry<String, OptionCategory> entry : source.categories.entrySet()) {
            if (!allowedCategories.isEmpty() && !allowedCategories.contains(entry.getKey())) {
                continue;
            }

            OptionCategory category = new OptionCategory();
            for (OptionSubcategory subcategory : entry.getValue().subcategories) {
                if (subcategory == null) {
                    continue;
                }
                if (!allowedSubcategories.isEmpty() && !allowedSubcategories.contains(subcategory.getName())) {
                    continue;
                }
                OptionSubcategory filteredSubcategory = new OptionSubcategory(subcategory.getName(), entry.getKey());
                filteredSubcategory.options.addAll(subcategory.options);
                filteredSubcategory.topButtons.addAll(subcategory.topButtons);
                filteredSubcategory.bottomButtons.addAll(subcategory.bottomButtons);
                category.subcategories.add(filteredSubcategory);
            }

            if (!category.subcategories.isEmpty()) {
                filtered.categories.put(entry.getKey(), category);
            }
        }

        return filtered;
    }

    private static Set<String> asSet(String[] values) {
        Set<String> set = new LinkedHashSet<String>();
        if (values == null) {
            return set;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                set.add(value);
            }
        }
        return set;
    }
}
