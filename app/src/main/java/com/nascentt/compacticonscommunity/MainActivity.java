package com.nascentt.compacticonscommunity;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.ViewConfiguration;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Original Java gallery UI using the pack's catalog/category data and artwork. */
public final class MainActivity extends Activity {
    private static final int BACKGROUND = Color.rgb(37, 42, 50);
    private static final int TOOLBAR = Color.rgb(28, 32, 39);
    private static final int ACTIVE = Color.rgb(246, 247, 249);
    private static final int MUTED = Color.rgb(160, 166, 174);
    private static final String PREFS = "compact_icons_gallery";
    private static final String FAVORITES_KEY = "favorites";

    private final List<IconCategory> categories = new ArrayList<>();
    private final Map<String, IconItem> itemByName = new LinkedHashMap<>();
    private final List<IconItem> visibleIcons = new ArrayList<>();
    private final Set<String> favorites = new LinkedHashSet<>();

    private GridView grid;
    private EditText search;
    private LinearLayout searchRow;
    private LinearLayout tabs;
    private TextView countLabel;
    private TextView screenTitle;
    private ImageView favoriteButton;
    private HorizontalScrollView categoryScroll;
    private IconAdapter adapter;
    private int selectedCategory;
    private boolean favoritesScreen;
    private boolean searchVisible;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.rgb(31, 51, 75));
        loadCatalogAndCategories();
        loadFavorites();
        buildScreen();
        selectCategory(0);
    }

    private void loadCatalogAndCategories() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open("icon_categories.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\t", 3);
                if (parts.length != 3) continue;
                String categoryKey = parts[0];
                String categoryLabel = parts[1];
                String drawableName = parts[2];
                int drawableId = getResources().getIdentifier(drawableName, "drawable", getPackageName());
                if (drawableId == 0) continue;

                IconItem item = itemByName.get(drawableName);
                if (item == null) {
                    item = new IconItem(drawableName, drawableId);
                    itemByName.put(drawableName, item);
                }
                IconCategory category = findCategory(categoryKey);
                if (category == null) {
                    category = new IconCategory(categoryKey, categoryLabel);
                    categories.add(category);
                }
                category.icons.add(item);
            }
        } catch (Exception ignored) {
            // Keep the activity usable enough to show an empty catalog and drawer.
        }
    }

    private IconCategory findCategory(String key) {
        for (IconCategory category : categories) if (category.key.equals(key)) return category;
        return null;
    }

    private void loadFavorites() {
        favorites.addAll(getSharedPreferences(PREFS, MODE_PRIVATE).getStringSet(FAVORITES_KEY, new LinkedHashSet<>()));
    }

    private void saveFavorites() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putStringSet(FAVORITES_KEY, new LinkedHashSet<>(favorites)).apply();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(0, top, 0, bottom);
            return insets;
        });

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), 0, dp(10), 0);
        toolbar.setBackgroundColor(TOOLBAR);

        ImageView menu = toolbarIcon(R.drawable.ic_menu, "Open navigation menu");
        toolbar.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(56)));
        menu.setOnClickListener(v -> showNavigationDrawer());

        screenTitle = text("Icons", 21, ACTIVE, true);
        toolbar.addView(screenTitle, new LinearLayout.LayoutParams(0, -2, 1));
        countLabel = text("", 13, MUTED, false);
        toolbar.addView(countLabel);

        ImageView searchButton = toolbarIcon(R.drawable.ic_search, "Search icons");
        toolbar.addView(searchButton, new LinearLayout.LayoutParams(dp(48), dp(56)));
        searchButton.setOnClickListener(v -> setSearchVisible(!searchVisible));

        favoriteButton = toolbarIcon(R.drawable.ic_star_outline, "Open Favorites");
        toolbar.addView(favoriteButton, new LinearLayout.LayoutParams(dp(48), dp(56)));
        favoriteButton.setOnClickListener(v -> showFavoritesScreen());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(56)));

        searchRow = new LinearLayout(this);
        searchRow.setPadding(dp(14), dp(8), dp(14), dp(8));
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(ACTIVE);
        search.setHintTextColor(MUTED);
        search.setHint("Search icons");
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackgroundColor(Color.rgb(47, 53, 63));
        searchRow.addView(search, new LinearLayout.LayoutParams(-1, dp(42)));
        searchRow.setVisibility(View.GONE);
        root.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderGrid(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        categoryScroll = new HorizontalScrollView(this);
        categoryScroll.setHorizontalScrollBarEnabled(false);
        tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        categoryScroll.addView(tabs, new HorizontalScrollView.LayoutParams(-2, dp(62)));
        root.addView(categoryScroll, new LinearLayout.LayoutParams(-1, dp(62)));
        buildCategoryTabs();

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(48));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(2));
        grid.setVerticalSpacing(dp(8));
        grid.setPadding(dp(8), dp(7), dp(8), dp(14));
        grid.setClipToPadding(false);
        grid.setBackgroundColor(BACKGROUND);
        adapter = new IconAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> showIcon(visibleIcons.get(position)));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            toggleFavorite(visibleIcons.get(position));
            return true;
        });
        SwipeFrameLayout swipeArea = new SwipeFrameLayout(this);
        swipeArea.setOnCategorySwipe(direction -> {
            if (favoritesScreen || categories.isEmpty()) return;
            int nextCategory = selectedCategory + direction;
            if (nextCategory >= 0 && nextCategory < categories.size()) selectCategory(nextCategory);
        });
        swipeArea.addView(grid, new FrameLayout.LayoutParams(-1, -1));
        root.addView(swipeArea, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        updateFavoriteButton();
    }

    private void buildCategoryTabs() {
        tabs.removeAllViews();
        for (int i = 0; i < categories.size(); i++) {
            final int index = i;
            IconCategory category = categories.get(i);
            LinearLayout tab = new LinearLayout(this);
            tab.setGravity(Gravity.CENTER);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setPadding(dp(15), 0, dp(15), 0);
            TextView label = text(category.label.toUpperCase(Locale.ROOT), 13, MUTED, true);
            label.setGravity(Gravity.CENTER);
            tab.addView(label, new LinearLayout.LayoutParams(-2, 0, 1));
            View underline = new View(this);
            underline.setBackgroundColor(Color.TRANSPARENT);
            tab.addView(underline, new LinearLayout.LayoutParams(-1, dp(2)));
            tab.setTag(new TabViews(label, underline));
            tab.setOnClickListener(v -> selectCategory(index));
            tabs.addView(tab, new LinearLayout.LayoutParams(-2, -1));
        }
    }

    private void selectCategory(int index) {
        if (categories.isEmpty()) return;
        selectedCategory = Math.max(0, Math.min(index, categories.size() - 1));
        favoritesScreen = false;
        categoryScroll.setVisibility(View.VISIBLE);
        screenTitle.setText("Icons");
        favoriteButton.setVisibility(View.VISIBLE);
        updateFavoriteButton();
        for (int i = 0; i < tabs.getChildCount(); i++) {
            View tab = tabs.getChildAt(i);
            TabViews parts = (TabViews) tab.getTag();
            boolean selected = i == selectedCategory;
            parts.label.setTextColor(selected ? ACTIVE : MUTED);
            parts.underline.setBackgroundColor(selected ? ACTIVE : Color.TRANSPARENT);
        }
        View selectedTab = tabs.getChildAt(selectedCategory);
        if (selectedTab != null) {
            int targetX = selectedTab.getLeft() - (categoryScroll.getWidth() - selectedTab.getWidth()) / 2;
            categoryScroll.smoothScrollTo(Math.max(0, targetX), 0);
        }
        renderGrid();
    }

    private void renderGrid() {
        if (grid == null || adapter == null || categories.isEmpty()) return;
        visibleIcons.clear();
        String query = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<IconItem> source = new ArrayList<>();
        if (favoritesScreen) {
            for (String name : favorites) {
                IconItem item = itemByName.get(name);
                if (item != null) source.add(item);
            }
        } else {
            source.addAll(categories.get(selectedCategory).icons);
        }
        for (IconItem item : source) {
            if (!query.isEmpty() && !item.name.toLowerCase(Locale.ROOT).contains(query)
                    && !item.label.toLowerCase(Locale.ROOT).contains(query)) continue;
            visibleIcons.add(item);
        }
        if (countLabel != null) countLabel.setText(visibleIcons.size() + " icons");
        adapter.notifyDataSetChanged();
    }

    private void showFavoritesScreen() {
        favoritesScreen = true;
        categoryScroll.setVisibility(View.GONE);
        screenTitle.setText("Favorites");
        favoriteButton.setVisibility(View.GONE);
        renderGrid();
    }

    @Override
    public void onBackPressed() {
        if (favoritesScreen) {
            selectCategory(selectedCategory);
        } else {
            super.onBackPressed();
        }
    }

    private void setSearchVisible(boolean visible) {
        searchVisible = visible;
        searchRow.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) {
            search.requestFocus();
        } else {
            search.setText("");
        }
    }

    private ImageView toolbarIcon(int drawable, String description) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(drawable);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(12), dp(12), dp(12), dp(12));
        icon.setContentDescription(description);
        return icon;
    }

    private void showNavigationDrawer() {
        Dialog drawer = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setTag(drawer);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(TOOLBAR);
        panel.setPadding(0, dp(12), 0, dp(12));

        TextView heading = text("CompactIcons", 21, ACTIVE, true);
        heading.setPadding(dp(22), dp(22), dp(18), dp(4));
        panel.addView(heading);
        TextView summary = text("Icon pack  •  " + itemByName.size() + " icons", 13, MUTED, false);
        summary.setPadding(dp(22), 0, dp(18), dp(20));
        panel.addView(summary);
        panel.addView(separator());

        addDrawerItem(panel, "Browse all icons", () -> selectCategory(0));
        for (int i = 1; i < categories.size(); i++) {
            final int categoryIndex = i;
            addDrawerItem(panel, categories.get(i).label, () -> selectCategory(categoryIndex));
        }
        panel.addView(separator());
        addDrawerItem(panel, "Favorites", this::showFavoritesScreen);
        addDrawerItem(panel, "Apply icon pack", this::showApplyHelp);
        addDrawerItem(panel, "About & credits", this::showAbout);

        drawer.setContentView(panel);
        drawer.setCancelable(true);
        Window window = drawer.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(TOOLBAR));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = Math.min(dp(320), getResources().getDisplayMetrics().widthPixels - dp(48));
            params.height = WindowManager.LayoutParams.MATCH_PARENT;
            params.gravity = Gravity.START | Gravity.TOP;
            params.dimAmount = 0.55f;
            window.setAttributes(params);
        }
        drawer.show();
        window = drawer.getWindow();
        if (window != null) window.setLayout(Math.min(dp(320), getResources().getDisplayMetrics().widthPixels - dp(48)), WindowManager.LayoutParams.MATCH_PARENT);
    }

    private void addDrawerItem(LinearLayout panel, String label, Runnable action) {
        TextView row = text(label, 15, ACTIVE, false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(22), 0, dp(18), 0);
        panel.addView(row, new LinearLayout.LayoutParams(-1, dp(50)));
        row.setOnClickListener(v -> {
            action.run();
            Dialog dialog = (Dialog) panel.getTag();
            if (dialog != null) dialog.dismiss();
        });
    }

    private View separator() {
        View line = new View(this);
        line.setBackgroundColor(Color.rgb(55, 61, 71));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.setMargins(dp(16), dp(4), dp(16), dp(8));
        line.setLayoutParams(params);
        return line;
    }

    private void showIcon(IconItem item) {
        ImageView preview = new ImageView(this);
        preview.setImageResource(item.drawableId);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setPadding(dp(30), dp(24), dp(30), dp(24));
        String action = favorites.contains(item.name) ? "Remove favorite" : "Add to favorites";
        new AlertDialog.Builder(this)
                .setTitle(item.label)
                .setView(preview)
                .setMessage(item.name)
                .setNeutralButton(action, (dialog, which) -> toggleFavorite(item))
                .setPositiveButton("Close", null)
                .show();
    }

    private void toggleFavorite(IconItem item) {
        if (favorites.contains(item.name)) favorites.remove(item.name);
        else favorites.add(item.name);
        saveFavorites();
        updateFavoriteButton();
        renderGrid();
    }

    private void updateFavoriteButton() {
        if (favoriteButton != null) {
            favoriteButton.setImageResource(R.drawable.ic_star_outline);
            favoriteButton.setContentDescription("Open Favorites");
        }
    }

    private void showApplyHelp() {
        new AlertDialog.Builder(this)
                .setTitle("Apply icon pack")
                .setMessage("Open your launcher's home-screen settings, choose Icons or Theme, then select CompactIcons. Some launchers may require opening their theme picker first.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void showAbout() {
        TextView message = new TextView(this);
        message.setText("CompactIcons is an independent showcase for the Compacticons icon artwork by TatosXL. Browse the original icon categories, search, or save favorites.\n\nOriginal artwork by TatosXL:\nhttps://www.deviantart.com/tatosxl/art/Compacticons-479216575\n\nThis community app is not an official TatosXL release. Artwork rights are separate from the showcase code license.");
        message.setTextSize(16);
        message.setPadding(dp(24), dp(8), dp(24), dp(8));
        message.setAutoLinkMask(Linkify.WEB_URLS);
        message.setLinksClickable(true);
        message.setMovementMethod(LinkMovementMethod.getInstance());
        new AlertDialog.Builder(this)
                .setTitle("About CompactIcons")
                .setView(message)
                .setPositiveButton("Close", null)
                .show();
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class IconAdapter extends BaseAdapter {
        @Override public int getCount() { return visibleIcons.size(); }
        @Override public Object getItem(int position) { return visibleIcons.get(position); }
        @Override public long getItemId(int position) { return visibleIcons.get(position).name.hashCode(); }

        @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
            FrameLayout cell;
            ImageView image;
            if (convertView instanceof FrameLayout) {
                cell = (FrameLayout) convertView;
                image = (ImageView) cell.getChildAt(0);
            } else {
                cell = new FrameLayout(MainActivity.this);
                image = new ImageView(MainActivity.this);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER);
                cell.addView(image, params);
                cell.setLayoutParams(new GridView.LayoutParams(-1, dp(52)));
            }
            IconItem item = visibleIcons.get(position);
            image.setImageResource(item.drawableId);
            cell.setContentDescription(item.label);
            return cell;
        }
    }

    private interface CategorySwipeListener {
        void onSwipe(int direction);
    }

    /** Intercepts horizontal gestures above the grid so item taps and vertical scrolling remain intact. */
    private final class SwipeFrameLayout extends FrameLayout {
        private final int touchSlop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        private float downX;
        private float downY;
        private boolean swiping;
        private CategorySwipeListener swipeListener;

        SwipeFrameLayout(Activity context) {
            super(context);
            setClickable(true);
        }

        void setOnCategorySwipe(CategorySwipeListener listener) {
            swipeListener = listener;
        }

        @Override
        public boolean onInterceptTouchEvent(android.view.MotionEvent event) {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    swiping = false;
                    return false;
                case android.view.MotionEvent.ACTION_MOVE:
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        swiping = true;
                        return true;
                    }
                    return false;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (!swiping) return false;
                    return true;
                default:
                    return swiping;
            }
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent event) {
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP && swiping) {
                float dx = event.getX() - downX;
                if (swipeListener != null && Math.abs(dx) > touchSlop * 2) {
                    swipeListener.onSwipe(dx < 0 ? 1 : -1);
                }
                swiping = false;
                return true;
            }
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL) {
                swiping = false;
                return true;
            }
            return swiping;
        }
    }

    private static final class IconCategory {
        final String key;
        final String label;
        final List<IconItem> icons = new ArrayList<>();
        IconCategory(String key, String label) { this.key = key; this.label = label; }
    }

    private static final class IconItem {
        final String name;
        final String label;
        final int drawableId;
        IconItem(String name, int drawableId) {
            this.name = name;
            this.drawableId = drawableId;
            StringBuilder display = new StringBuilder();
            for (String part : name.split("_")) {
                if (part.isEmpty()) continue;
                if (display.length() > 0) display.append(' ');
                display.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
            this.label = display.toString();
        }
    }

    private static final class TabViews {
        final TextView label;
        final View underline;
        TabViews(TextView label, View underline) { this.label = label; this.underline = underline; }
    }
}
