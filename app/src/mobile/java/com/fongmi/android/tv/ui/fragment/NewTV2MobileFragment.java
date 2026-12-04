package com.fongmi.android.tv.ui.fragment;

import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;
import androidx.viewpager2.widget.ViewPager2;

import com.bumptech.glide.Glide;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.TmdbStore;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.History;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.bean.TmdbArt;
import com.fongmi.android.tv.ui.activity.DownloadActivity;
import com.fongmi.android.tv.ui.activity.HistoryActivity;
import com.fongmi.android.tv.ui.activity.HomeActivity;
import com.fongmi.android.tv.ui.activity.KeepActivity;
import com.fongmi.android.tv.ui.activity.SearchActivity;
import com.fongmi.android.tv.ui.activity.VideoActivity;
import com.fongmi.android.tv.ui.dialog.SiteDialog;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.SiteListener;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.NewTV2HomeData;
import com.fongmi.android.tv.utils.ImgUtil;
import com.fongmi.android.tv.setting.Setting;

import com.fongmi.android.tv.event.ConfigEvent;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Touch-first NewTV2 home for the mobile flavor. TV layouts and navigation remain untouched. */
public class NewTV2MobileFragment extends BaseFragment implements SiteListener {

    private static final int BG = 0xFF151B25;
    private static final int BG_DEEP = 0xFF10151E;
    private static final int MUTED = 0xFF9A9DA7;
    private static final Pattern EPISODE = Pattern.compile("(?i)(?:s\\d{1,2}e|ep|e)(\\d{1,3})");
    private static final Pattern CHINESE_EPISODE = Pattern.compile("第\\s*(\\d{1,4})\\s*([集话回期篇])");
    private LinearLayout content;
    private ScrollView homeScroll;
    private LinearLayout homeToolbar;
    private ProgressBar startupLoading;
    private boolean homeDataRequested;
    private ViewPager2 heroPager;
    private HeroAdapter heroAdapter;
    private HistoryAdapter historyAdapter;
    private View historyTitle;
    private TextView sourceName;
    private RecyclerView historyList;
    private final TextView[] boardTitles = new TextView[4];
    private final BoardAdapter[] boardAdapters = new BoardAdapter[4];
    private final Handler heroHandler = new Handler(Looper.getMainLooper());
    private final Runnable heroAutoScroll = new Runnable() {
        @Override
        public void run() {
            if (heroPager != null && heroAdapter != null && heroAdapter.getItemCount() > 1) {
                heroPager.setCurrentItem((heroPager.getCurrentItem() + 1) % heroAdapter.getItemCount(), true);
            }
            heroHandler.postDelayed(this, 7000);
        }
    };

    public static NewTV2MobileFragment newInstance() {
        return new NewTV2MobileFragment();
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        FrameLayout root = new FrameLayout(requireContext());
        root.setBackground(background());

        LinearLayout toolbar = new LinearLayout(requireContext());
        homeToolbar = toolbar;
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), dp(4), dp(12), dp(4));
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable toolbarBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC101722, 0x66101722, 0x00101722});
        toolbar.setBackground(toolbarBg);
        toolbar.setElevation(dp(8));

        ImageView sourceAvatar = new ImageView(requireContext());
        sourceAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable avatarShape = new GradientDrawable();
        avatarShape.setColor(0xFF344052);
        avatarShape.setShape(GradientDrawable.OVAL);
        sourceAvatar.setBackground(avatarShape);
        sourceAvatar.setClipToOutline(true);
        LinearLayout sourceGroup = new LinearLayout(requireContext());
        sourceGroup.setGravity(Gravity.CENTER_VERTICAL);
        sourceGroup.setClickable(true);
        sourceGroup.setFocusable(true);
        sourceGroup.setOnClickListener(v -> SiteDialog.create().change().show(this));
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        avatarParams.rightMargin = dp(9);
        sourceGroup.addView(sourceAvatar, avatarParams);
        sourceName = new TextView(requireContext());
        sourceName.setTextColor(Color.WHITE);
        sourceName.setTextSize(14);
        sourceName.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sourceName.setSingleLine(true);
        sourceName.setHorizontallyScrolling(true);
        sourceName.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        sourceName.setMarqueeRepeatLimit(-1);
        sourceName.setSelected(true);
        sourceGroup.addView(sourceName, new LinearLayout.LayoutParams(dp(112), -2));
        toolbar.addView(sourceGroup, new LinearLayout.LayoutParams(-2, dp(48)));
        sourceGroup.setContentDescription("切换点播源");
        updateSourceName();
        String sourceLogo = VodConfig.get().getConfig().getLogo();
        if (sourceLogo != null && !sourceLogo.trim().isEmpty()) {
            Glide.with(this).load(ImgUtil.getUrl(sourceLogo)).circleCrop().placeholder(avatarShape).into(sourceAvatar);
        }

        View toolbarSpacer = new View(requireContext());
        toolbar.addView(toolbarSpacer, new LinearLayout.LayoutParams(0, 1, 1));
        addAction(toolbar, R.drawable.ic_action_search, v -> SearchActivity.start(requireActivity()));
        addAction(toolbar, R.drawable.ic_action_keep, v -> KeepActivity.start(requireActivity()));
        addAction(toolbar, R.drawable.ic_action_download, v -> DownloadActivity.start(requireActivity()));

        ScrollView scroll = new ScrollView(requireContext());
        homeScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams toolbarParams = new FrameLayout.LayoutParams(-1, dp(56), Gravity.TOP);
        root.addView(toolbar, toolbarParams);

        content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(background());
        content.setPadding(0, 0, 0, dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        heroPager = new ViewPager2(requireContext());
        heroPager.setOrientation(ViewPager2.ORIENTATION_HORIZONTAL);
        heroAdapter = new HeroAdapter();
        heroPager.setAdapter(heroAdapter);
        content.addView(heroPager, new LinearLayout.LayoutParams(-1, dp(402)));

        historyTitle = addSectionTitle("继续观看", true, v -> HistoryActivity.start(requireActivity()));
        historyList = horizontalList();
        historyAdapter = new HistoryAdapter();
        historyList.setAdapter(historyAdapter);
        content.addView(historyList, new LinearLayout.LayoutParams(-1, dp(166)));
        loadHistory();

        addBoardSection("最新电影", 0);
        addBoardSection("最新剧集", 1);
        addBoardSection("热门电影", 2);
        addBoardSection("热门剧集", 3);

        startupLoading = new ProgressBar(requireContext());
        startupLoading.setIndeterminate(true);
        root.addView(startupLoading, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
        setHomeLoading(VodConfig.get().getSites().isEmpty());

        return () -> root;
    }

    @Override
    protected void initView() {
        EventBus.getDefault().register(this);
        loadHistory();
        if (VodConfig.get().getSites().isEmpty()) setHomeLoading(true);
        else showHomeContent();
    }

    private void setHomeLoading(boolean loading) {
        if (homeScroll != null) homeScroll.setVisibility(loading ? View.GONE : View.VISIBLE);
        if (homeToolbar != null) homeToolbar.setVisibility(loading ? View.GONE : View.VISIBLE);
        if (startupLoading != null) startupLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showHomeContent() {
        if (homeScroll == null) return;
        setHomeLoading(false);
        if (homeDataRequested) return;
        homeDataRequested = true;
        NewTV2HomeData.loadHero(items -> {
            if (!isAdded() || heroAdapter == null) return;
            heroAdapter.setItems(items);
        });
        for (int i = 0; i < boardAdapters.length; i++) {
            final int index = i;
            NewTV2HomeData.loadBoard(i, items -> {
                if (!isAdded() || boardAdapters[index] == null) return;
                boardAdapters[index].setItems(items);
            });
        }
    }

    @Override
    protected void initEvent() {
        heroPager.setPageTransformer((page, position) -> {
            page.setAlpha(1f - Math.min(0.35f, Math.abs(position) * 0.35f));
            page.setTranslationX(-position * dp(18));
        });
    }

    private void addBoardSection(String title, int index) {
        View heading = addSectionTitle(title, false, null);
        if (heading instanceof ViewGroup group && group.getChildAt(0) instanceof TextView label) boardTitles[index] = label;
        RecyclerView list = horizontalList();
        BoardAdapter adapter = new BoardAdapter();
        boardAdapters[index] = adapter;
        list.setAdapter(adapter);
        content.addView(list, new LinearLayout.LayoutParams(-1, dp(196)));
    }

    private View addSectionTitle(String title, boolean top, View.OnClickListener action) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(top ? 14 : 22), dp(18), dp(10));
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        TextView label = new TextView(requireContext());
        label.setText(title);
        label.setTextColor(Color.WHITE);
        label.setTextSize(18);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        if (action != null) {
            TextView more = new TextView(requireContext());
            more.setText("全部");
            more.setTextColor(MUTED);
            more.setTextSize(13);
            more.setOnClickListener(action);
            row.addView(more);
        }
        return row;
    }

    private RecyclerView horizontalList() {
        RecyclerView list = new RecyclerView(requireContext());
        list.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        list.setHasFixedSize(true);
        list.setClipToPadding(false);
        list.setPadding(dp(12), 0, dp(12), 0);
        list.setNestedScrollingEnabled(false);
        return list;
    }

    private void addAction(LinearLayout row, int icon, View.OnClickListener listener) {
        ImageButton button = new ImageButton(requireContext());
        button.setImageResource(icon);
        button.setColorFilter(Color.WHITE);
        button.setBackgroundResource(android.R.color.transparent);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(9), dp(9), dp(9), dp(9));
        button.setContentDescription(getResources().getResourceEntryName(icon));
        button.setOnClickListener(listener);
        row.addView(button, new LinearLayout.LayoutParams(dp(44), dp(44)));
    }

    private void updateSourceName() {
        if (sourceName != null) {
            String name = VodConfig.get().getHome().getName();
            sourceName.setText(name.isEmpty() ? VodConfig.get().getConfig().getName() : name);
        }
    }

    @Override
    public void setSite(Site item) {
        VodConfig config = VodConfig.get();
        config.setHome(item);
        List<Site> sites = config.getSites();
        boolean firstSite = !sites.isEmpty() && sites.get(0).equals(item);
        if (isAdded() && requireActivity() instanceof HomeActivity activity) {
            if (firstSite) activity.showNewTV2Home();
            else activity.showClassicVod();
        }
    }

    private void loadHistory() {
        if (historyAdapter == null) return;
        List<History> items = History.getNewTV2();
        historyAdapter.setItems(items);
        int visibility = items.isEmpty() ? View.GONE : View.VISIBLE;
        if (historyTitle != null) historyTitle.setVisibility(visibility);
        if (historyList != null) historyList.setVisibility(visibility);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConfigEvent(ConfigEvent event) {
        if (event.isVod()) showHomeContent();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRefreshEvent(com.fongmi.android.tv.event.RefreshEvent event) {
        if (event.getType() == com.fongmi.android.tv.event.RefreshEvent.Type.HISTORY) loadHistory();
        else if (event.getType() == com.fongmi.android.tv.event.RefreshEvent.Type.HOME) updateSourceName();
    }


    @Override
    public void onResume() {
        super.onResume();
        heroHandler.removeCallbacks(heroAutoScroll);
        heroHandler.postDelayed(heroAutoScroll, 7000);
    }

    @Override
    public void onPause() {
        heroHandler.removeCallbacks(heroAutoScroll);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        heroHandler.removeCallbacks(heroAutoScroll);
        EventBus.getDefault().unregister(this);
        heroPager = null;
        heroAdapter = null;
        historyAdapter = null;
        content = null;
        homeScroll = null;
        homeToolbar = null;
        startupLoading = null;
        homeDataRequested = false;
        sourceName = null;
        super.onDestroyView();
    }

    private void playHistory(History item) {
        Config config = Config.find(item.getCid());
        if (config == null || item.getCid() == VodConfig.getCid()) {
            VideoActivity.start(requireActivity(), item.getSiteKey(), item.getVodId(), item.getVodName(), item.getVodPic());
            return;
        }
        VodConfig.load(config, new Callback() {
            @Override
            public void success() {
                if (isAdded()) VideoActivity.start(requireActivity(), item.getSiteKey(), item.getVodId(), item.getVodName(), item.getVodPic());
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
            }
        });
    }

    private GradientDrawable background() {
        int accent = Setting.getDynamicColor();
        if (accent == 0) {
            return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF202A39, 0xFF171E29, BG_DEEP});
        }
        // Use a brighter, more saturated accent-led gradient while retaining
        // a dark lower edge so white text and poster artwork remain readable.
        int highlight = blendColor(accent, Color.WHITE, 0.12f);
        int top = blendColor(0xFF202A39, accent, 0.78f);
        int middle = blendColor(0xFF171E29, accent, 0.58f);
        int lower = blendColor(BG_DEEP, accent, 0.36f);
        int bottom = blendColor(BG_DEEP, accent, 0.20f);
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{highlight, top, middle, lower, bottom});
    }

    private int blendColor(int base, int accent, float amount) {
        float inverse = 1f - amount;
        return Color.rgb(
                Math.round(Color.red(base) * inverse + Color.red(accent) * amount),
                Math.round(Color.green(base) * inverse + Color.green(accent) * amount),
                Math.round(Color.blue(base) * inverse + Color.blue(accent) * amount));
    }

    private int dp(float value) {
        return Math.round(value * requireContext().getResources().getDisplayMetrics().density);
    }

    private final class HeroAdapter extends RecyclerView.Adapter<HeroHolder> {
        private final List<NewTV2HomeData.HeroItem> items = new ArrayList<>();

        void setItems(List<NewTV2HomeData.HeroItem> data) {
            items.clear();
            if (data != null) items.addAll(data);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public HeroHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FrameLayout frame = new FrameLayout(parent.getContext());
            // ViewPager2 requires every page root to occupy the full pager bounds.
            frame.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            frame.setBackgroundColor(BG);
            ImageView backdrop = new ImageView(parent.getContext());
            backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ColorMatrix brightness = new ColorMatrix(new float[]{1.14f, 0, 0, 0, 10, 0, 1.14f, 0, 0, 10, 0, 0, 1.14f, 0, 10, 0, 0, 0, 1, 0});
            backdrop.setColorFilter(new ColorMatrixColorFilter(brightness));
            FrameLayout.LayoutParams backdropParams = new FrameLayout.LayoutParams(-1, -1, Gravity.TOP);
            frame.addView(backdrop, backdropParams);
            View shade = new View(parent.getContext());
            GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00151B25, 0x08151B25, 0x48151B25, 0xF0151B25});
            shade.setBackground(gradient);
            FrameLayout.LayoutParams shadeParams = new FrameLayout.LayoutParams(-1, -1, Gravity.TOP);
            frame.addView(shade, shadeParams);
            LinearLayout details = new LinearLayout(parent.getContext());
            details.setOrientation(LinearLayout.VERTICAL);
            details.setGravity(Gravity.TOP);
            details.setBackgroundColor(Color.TRANSPARENT);
            details.setPadding(dp(18), dp(5), dp(18), dp(10));
            FrameLayout.LayoutParams detailsParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
            frame.addView(details, detailsParams);
            ImageView logo = new ImageView(parent.getContext());
            logo.setScaleType(ImageView.ScaleType.FIT_START);
            details.addView(logo, new LinearLayout.LayoutParams(dp(180), dp(54)));
            TextView title = new TextView(parent.getContext());
            title.setTextColor(Color.WHITE);
            title.setTextSize(23);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            details.addView(title);
            TextView meta = new TextView(parent.getContext());
            meta.setTextColor(0xFFD8D8DE);
            meta.setTextSize(12);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = dp(7);
            details.addView(meta, mp);
            TextView overview = new TextView(parent.getContext());
            overview.setTextColor(0xFFE0E0E4);
            overview.setTextSize(12);
            overview.setMaxLines(2);
            overview.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
            op.topMargin = dp(7);
            details.addView(overview, op);
            return new HeroHolder(frame, backdrop, logo, title, meta, overview);
        }

        @Override
        public void onBindViewHolder(@NonNull HeroHolder holder, int position) {
            NewTV2HomeData.HeroItem item = items.get(position);
            holder.item = item;
            TmdbArt cachedArt = TmdbStore.find(item.getTitle());
            File cachedBackdrop = cachedArt != null && cachedArt.hasBackdrop() ? cachedArt.getBackdropFile() : null;
            Object backdropSource = cachedBackdrop != null ? cachedBackdrop : NewTV2HomeData.proxyImage(item.getBackdrop(), "w1280");
            Glide.with(holder.backdrop).load(backdropSource).centerCrop().into(holder.backdrop);
            holder.title.setText(item.getTitle());
            holder.meta.setText(meta(item.getRating(), item.getYear(), item.getGenre()));
            holder.overview.setText(item.getDescription());
            holder.overview.setVisibility(item.getDescription().isEmpty() ? View.GONE : View.VISIBLE);
            File cachedLogo = cachedArt == null ? null : cachedArt.getLogoFile();
            boolean hasCachedLogo = cachedLogo != null && cachedLogo.isFile() && cachedLogo.length() > 0;
            if (item.getLogo().isEmpty() && !hasCachedLogo) {
                holder.logo.setVisibility(View.GONE);
                holder.title.setVisibility(View.VISIBLE);
            } else {
                holder.logo.setVisibility(View.VISIBLE);
                holder.title.setVisibility(View.GONE);
                Object logoSource = hasCachedLogo ? cachedLogo : NewTV2HomeData.proxyImage(item.getLogo(), "w500");
                Glide.with(holder.logo).load(logoSource).fitCenter().into(holder.logo);
            }
            holder.itemView.setOnClickListener(v -> SearchActivity.start(requireActivity(), item.getTitle()));
        }

        @Override
        public int getItemCount() { return items.size(); }
    }

    private final class HeroHolder extends RecyclerView.ViewHolder {
        final ImageView backdrop, logo;
        final TextView title, meta, overview;
        NewTV2HomeData.HeroItem item;
        HeroHolder(View root, ImageView backdrop, ImageView logo, TextView title, TextView meta, TextView overview) {
            super(root); this.backdrop = backdrop; this.logo = logo; this.title = title; this.meta = meta; this.overview = overview;
        }
    }

    private final class HistoryAdapter extends RecyclerView.Adapter<HistoryHolder> {
        private final List<History> items = new ArrayList<>();
        void setItems(List<History> data) { items.clear(); if (data != null) items.addAll(data); notifyDataSetChanged(); }
        @NonNull @Override public HistoryHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout card = new LinearLayout(parent.getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(5), 0, dp(5), 0);
            FrameLayout art = new FrameLayout(parent.getContext());
            ImageView image = new ImageView(parent.getContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable historyShape = new GradientDrawable();
            historyShape.setColor(0xFF252832);
            historyShape.setCornerRadius(dp(10));
            art.setBackground(historyShape);
            art.setClipToOutline(false);
            image.setBackground(historyShape);
            image.setClipToOutline(true);
            art.addView(image, new FrameLayout.LayoutParams(-1, -1));
            TextView meta = new TextView(parent.getContext());
            meta.setTextColor(Color.WHITE);
            meta.setTextSize(10);
            meta.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            meta.setGravity(Gravity.CENTER);
            meta.setSingleLine(true);
            meta.setHorizontallyScrolling(true);
            meta.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
            meta.setMarqueeRepeatLimit(-1);
            meta.setSelected(true);
            meta.setPadding(dp(5), dp(2), dp(5), dp(2));
            meta.setShadowLayer(dp(2), 0, dp(1), Color.BLACK);
            GradientDrawable metaBackground = new GradientDrawable();
            metaBackground.setColor(0xB3101722);
            metaBackground.setCornerRadius(dp(5));
            meta.setBackground(metaBackground);
            FrameLayout.LayoutParams metaParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
            metaParams.leftMargin = dp(7);
            metaParams.rightMargin = dp(7);
            metaParams.bottomMargin = dp(13);
            art.addView(meta, metaParams);
            ProgressBar progress = new ProgressBar(parent.getContext(), null, android.R.attr.progressBarStyleHorizontal);
            progress.setMax(1000);
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFFFB34D));
            progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x66FFFFFF));
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, dp(4), Gravity.BOTTOM);
            pp.leftMargin = dp(4);
            pp.rightMargin = dp(4);
            pp.bottomMargin = dp(5);
            art.addView(progress, pp);
            card.addView(art, new LinearLayout.LayoutParams(dp(96), dp(136)));
            TextView name = new TextView(parent.getContext());
            name.setTextColor(Color.WHITE); name.setTextSize(13); name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(96), -2);
            np.topMargin = dp(6);
            card.addView(name, np);
            return new HistoryHolder(card, image, progress, name, meta);
        }
        @Override public void onBindViewHolder(@NonNull HistoryHolder holder, int position) {
            History item = items.get(position); holder.item = item;
            TmdbArt art = TmdbStore.find(item.getVodName());
            File local = art != null ? art.getPosterFile() : null;
            if (local != null && (!local.isFile() || local.length() == 0)) local = null;
            if (local != null) Glide.with(holder.image).load(local).centerCrop().into(holder.image);
            else Glide.with(holder.image).load(ImgUtil.getUrl(item.getVodPic())).centerCrop().into(holder.image);
            holder.name.setText(item.getVodName());
            int percent = item.getDuration() > 0 && item.getPosition() >= 0
                    ? Math.max(0, Math.min(100, Math.round(item.getPosition() * 100f / item.getDuration()))) : -1;
            holder.progress.setProgress(percent < 0 ? 0 : percent * 10);
            holder.progress.setVisibility(percent < 0 ? View.GONE : View.VISIBLE);
            String episode = parseEpisode(item.getVodName().equals(item.getVodRemarks()) ? "" : item.getVodRemarks().trim());
            String progressText = percent >= 0 ? "已播:" + percent + "%" : "";
            holder.meta.setText(episode.isEmpty() ? progressText : progressText.isEmpty() ? episode : episode + " · " + progressText);
            holder.itemView.setOnClickListener(v -> playHistory(item));
        }
        @Override public int getItemCount() { return items.size(); }
    }

    private final class HistoryHolder extends RecyclerView.ViewHolder {
        final ImageView image; final ProgressBar progress; final TextView name, meta; History item;
        HistoryHolder(View root, ImageView image, ProgressBar progress, TextView name, TextView meta) {
            super(root); this.image=image; this.progress=progress; this.name=name; this.meta=meta;
        }
    }

    private final class BoardAdapter extends RecyclerView.Adapter<BoardHolder> {
        private final List<NewTV2HomeData.BoardItem> items = new ArrayList<>();
        void setItems(List<NewTV2HomeData.BoardItem> data) { items.clear(); if (data != null) items.addAll(data); notifyDataSetChanged(); }
        @NonNull @Override public BoardHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout card = new LinearLayout(parent.getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(5), 0, dp(5), 0);
            ImageView poster = new ImageView(parent.getContext());
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable posterShape = new GradientDrawable();
            posterShape.setColor(0xFF252832);
            posterShape.setCornerRadius(dp(10));
            poster.setBackground(posterShape);
            poster.setClipToOutline(true);
            card.addView(poster, new LinearLayout.LayoutParams(dp(96), dp(136)));
            TextView title = new TextView(parent.getContext());
            title.setTextColor(Color.WHITE); title.setTextSize(13); title.setMaxLines(1);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(96), -2);
            tp.topMargin = dp(6);
            card.addView(title, tp);
            TextView meta = new TextView(parent.getContext());
            meta.setTextColor(MUTED); meta.setTextSize(11);
            card.addView(meta, new LinearLayout.LayoutParams(dp(96), -2));
            return new BoardHolder(card, poster, title, meta);
        }
        @Override public void onBindViewHolder(@NonNull BoardHolder holder, int position) {
            NewTV2HomeData.BoardItem item = items.get(position);
            TmdbArt cachedArt = TmdbStore.find(item.getTitle());
            File cachedPoster = cachedArt == null ? null : cachedArt.getPosterFile();
            if (cachedPoster != null && (!cachedPoster.isFile() || cachedPoster.length() == 0)) cachedPoster = null;
            Object posterSource = cachedPoster != null ? cachedPoster : item.getPoster();
            Glide.with(holder.poster).load(posterSource).centerCrop().into(holder.poster);
            holder.title.setText(item.getTitle());
            holder.meta.setText(meta(item.getRating(), item.getYear(), ""));
            holder.itemView.setOnClickListener(v -> SearchActivity.start(requireActivity(), item.getTitle()));
        }
        @Override public int getItemCount() { return items.size(); }
    }

    private final class BoardHolder extends RecyclerView.ViewHolder {
        final ImageView poster; final TextView title, meta;
        BoardHolder(View root, ImageView poster, TextView title, TextView meta) {
            super(root); this.poster=poster; this.title=title; this.meta=meta;
        }
    }

    private static String parseEpisode(String remarks) {
        if (remarks == null || remarks.isEmpty()) return "";
        Matcher cn = CHINESE_EPISODE.matcher(remarks);
        if (cn.find()) return "第" + cn.group(1) + cn.group(2);
        Matcher matcher = EPISODE.matcher(remarks);
        if (matcher.find()) return "第" + matcher.group(1) + "集";
        if (remarks.matches("\\d{1,3}")) return "第" + Integer.parseInt(remarks) + "集";
        return remarks;
    }

    private String meta(String rating, String year, String genre) {
        StringBuilder text = new StringBuilder();
        if (rating != null && !rating.isEmpty()) text.append("评分 ").append(rating);
        if (year != null && !year.isEmpty()) { if (text.length() > 0) text.append("  ·  "); text.append(year); }
        if (genre != null && !genre.isEmpty()) { if (text.length() > 0) text.append("  ·  "); text.append(genre); }
        return text.toString();
    }
}
