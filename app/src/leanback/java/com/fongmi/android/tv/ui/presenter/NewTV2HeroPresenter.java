package com.fongmi.android.tv.ui.presenter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.LeadingMarginSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.Presenter;

import java.util.function.IntConsumer;
import java.io.File;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.TmdbStore;
import com.fongmi.android.tv.bean.TmdbArt;
import com.fongmi.android.tv.bean.NewTV2HeroRow;
import com.fongmi.android.tv.utils.NewTV2HomeData;

/**
 * NewTV2 hero row.
 * The details block is bottom-anchored. Its title box changes height according to the logo aspect
 * ratio (80/120/200dp), so metadata, synopsis and action move with the actual logo composition.
 * TMDB logos are only accepted when the decoded bitmap has real transparent edge pixels; a baked
 * checkerboard is rejected and the official image URL / text title are used as fallback.
 */
public final class NewTV2HeroPresenter extends Presenter {

    public interface OnClickListener {
        void onClick(NewTV2HomeData.HeroItem item);
    }

    private static final int HERO_HEIGHT_DP = 440;
    private static final int TITLE_TEXT_HEIGHT_DP = 120;
    private static final int TITLE_LOGO_MAX_WIDTH_DP = 300;
    private final OnClickListener listener;
    private final IntConsumer navigation;

    public NewTV2HeroPresenter(OnClickListener listener, IntConsumer navigation) {
        this.listener = listener;
        this.navigation = navigation;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent) {
        Context context = parent.getContext();
        FrameLayout root = new FrameLayout(context);
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, HERO_HEIGHT_DP)));
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setClipChildren(false);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        root.setId(R.id.newtv2HeroRow);
        root.setNextFocusUpId(R.id.newtv2NavHome);
        root.setClickable(true);

        // Like NewTV2's adapter_douban_hot: details are anchored to the bottom of the 440dp hero slot.
        LinearLayout details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(context, 48), 0, dp(context, 48), dp(context, 22));
        details.setClipChildren(false);
        FrameLayout.LayoutParams detailsParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        root.addView(details, detailsParams);

        TextView label = new TextView(context);
        label.setText(R.string.newtv2_hero_label);
        label.setTextColor(0xFFE58A45);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setLetterSpacing(0.08f);
        details.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Logo and text share one title box. Its height changes with the actual logo ratio.
        FrameLayout titleBox = new FrameLayout(context);
        LinearLayout.LayoutParams titleBoxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, TITLE_TEXT_HEIGHT_DP));
        titleBoxParams.topMargin = dp(context, 8);
        details.addView(titleBox, titleBoxParams);

        ImageView logo = new ImageView(context);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.BOTTOM | Gravity.START);
        titleBox.addView(logo, logoParams);
        logo.setVisibility(View.INVISIBLE);

        TextView title = new TextView(context);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 46);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        title.setLetterSpacing(-0.02f);
        title.setShadowLayer(dp(context, 2), 0f, dp(context, 1), 0x66000000);
        title.setIncludeFontPadding(false);
        title.setMaxLines(2);
        title.setVisibility(View.INVISIBLE);
        title.setMaxWidth(Math.max(1, context.getResources().getDisplayMetrics().widthPixels - dp(context, 96)));
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        titleBox.addView(title, titleParams);

        TextView meta = new TextView(context);
        meta.setTextColor(0xCCFFFFFF);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        meta.setMaxLines(1);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaParams.topMargin = dp(context, 10);
        details.addView(meta, metaParams);

        TextView overview = new TextView(context);
        overview.setTextColor(0xD9FFFFFF);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        overview.setMaxLines(2);
        overview.setEllipsize(TextUtils.TruncateAt.END);
        overview.setLineSpacing(dp(context, 2), 1.2f);
        LinearLayout.LayoutParams overviewParams = new LinearLayout.LayoutParams(
                Math.max(1, Math.round(context.getResources().getDisplayMetrics().widthPixels * 0.70f)),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        overviewParams.topMargin = dp(context, 6);
        
        details.addView(overview, overviewParams);

        TextView action = new TextView(context);
        action.setText(R.string.newtv2_hero_action);
        action.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        action.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        action.setGravity(Gravity.CENTER);
        action.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        action.setFocusable(false);
        action.setClickable(false);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 40));
        actionParams.topMargin = dp(context, 16);
        details.addView(action, actionParams);

        HeroHolder holder = new HeroHolder(root, titleBox, logo, title, meta, overview, action);
        root.setOnFocusChangeListener((view, focused) -> styleAction(holder, focused));
        root.setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || navigation == null) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                navigation.accept(-1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                navigation.accept(1);
                return true;
            }
            return false;
        });
        root.setOnClickListener(view -> {
            if (holder.item != null && listener != null) listener.onClick(holder.item);
        });
        styleAction(holder, false);
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder viewHolder, Object item) {
        HeroHolder holder = (HeroHolder) viewHolder;
        NewTV2HomeData.HeroItem data = ((NewTV2HeroRow) item).getItem();
        holder.item = data;
        Glide.with(holder.logo).clear(holder.logo);
        holder.logo.setImageDrawable(null);
        applyTextTitleBox(holder);
        holder.logo.setVisibility(View.INVISIBLE);
        holder.title.setVisibility(View.INVISIBLE);
        holder.meta.setVisibility(View.GONE);
        holder.overview.setVisibility(View.GONE);
        holder.action.setVisibility(data == null ? View.GONE : View.VISIBLE);

        if (data == null) {
            holder.title.setText("");
            holder.titleBox.setVisibility(View.INVISIBLE);
            return;
        }
        holder.titleBox.setVisibility(View.VISIBLE);
        holder.title.setText(data.getTitle());

        // Do not decode local logo files synchronously on the UI thread; switching the hero
        // should remain immediate even when the logo cache contains a large original PNG.
        String cachedLogo = findLogoFile(data.getTitle());
        if (!TextUtils.isEmpty(cachedLogo)) {
            loadLocalLogo(holder, data, cachedLogo);
        }

        StringBuilder meta = new StringBuilder();
        if (!TextUtils.isEmpty(data.getRating())) meta.append("TMDB ").append(data.getRating());
        if (!TextUtils.isEmpty(data.getYear())) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append(data.getYear());
        }
        if (!TextUtils.isEmpty(data.getGenre())) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append(data.getGenre());
        }
        if (meta.length() > 0) {
            holder.meta.setText(meta.toString());
            holder.meta.setVisibility(View.VISIBLE);
        }
        if (!TextUtils.isEmpty(data.getDescription())) {
            SpannableString overview = new SpannableString(data.getDescription());
            int indent = Math.max(1, Math.round(holder.overview.getTextSize() * 2f));
            overview.setSpan(new LeadingMarginSpan.Standard(indent, 0), 0, overview.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            holder.overview.setText(overview);
            holder.overview.setVisibility(View.VISIBLE);
        }

        if (TextUtils.isEmpty(cachedLogo)) {
            if (!TextUtils.isEmpty(data.getLogo())) {
                loadRemoteLogo(holder, data, false);
            } else {
                showFallbackTitle(holder);
            }
        }
    }

    @Override
    public void onUnbindViewHolder(@NonNull ViewHolder viewHolder) {
        HeroHolder holder = (HeroHolder) viewHolder;
        holder.item = null;
        Glide.with(holder.logo).clear(holder.logo);
        holder.logo.setImageDrawable(null);
        holder.logo.setVisibility(View.INVISIBLE);
        holder.title.setVisibility(View.INVISIBLE);
    }

    /** Request the original PNG and reject images where a checkerboard has been baked into opaque pixels. */
    private void loadRemoteLogo(HeroHolder holder, NewTV2HomeData.HeroItem item, boolean official) {
        String path = item.getLogo();
        String url = official ? NewTV2HomeData.officialImage(path, "original")
                : NewTV2HomeData.proxyImage(path, "original");
        if (TextUtils.isEmpty(url)) {
            showFallbackTitle(holder);
            return;
        }
        Glide.with(holder.logo).load(url)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .override(Target.SIZE_ORIGINAL)
                .dontAnimate()
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                @NonNull Target<Drawable> target, boolean first) {
                        if (!isCurrent(holder, item)) return true;
                        try {
                            retryOfficialOrFallback(holder, item, official, url);
                        } catch (RuntimeException callbackError) {
                            showFallbackTitleSafely(holder);
                        }
                        return true;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, Object model,
                                                   @NonNull Target<Drawable> target,
                                                   @Nullable com.bumptech.glide.load.DataSource source,
                                                   boolean first) {
                        if (!isCurrent(holder, item)) return true;
                        try {
                            Bitmap bitmap = resource instanceof BitmapDrawable
                                    ? ((BitmapDrawable) resource).getBitmap() : null;
                            if (hasTransparentEdge(bitmap)) {
                                bindLogo(holder, bitmap);
                            } else {
                                retryOfficialOrFallback(holder, item, official, url);
                            }
                        } catch (RuntimeException callbackError) {
                            showFallbackTitleSafely(holder);
                        }
                        return true;
                    }
                }).into(holder.logo);
    }

    private void retryOfficialOrFallback(HeroHolder holder, NewTV2HomeData.HeroItem item,
                                         boolean official, String attemptedUrl) {
        String fallback = NewTV2HomeData.officialImage(item.getLogo(), "original");
        if (!official && !TextUtils.isEmpty(fallback) && !fallback.equals(attemptedUrl)) {
            loadRemoteLogo(holder, item, true);
        } else {
            showFallbackTitle(holder);
        }
    }

    private static boolean isCurrent(HeroHolder holder, NewTV2HomeData.HeroItem item) {
        return holder.item != null && TextUtils.equals(holder.item.getTitle(), item.getTitle());
    }

    /**
     * A PNG extension alone does not mean the background is transparent.
     * Sample a narrow border: real clear-logos have transparent edge pixels; baked checkerboards do not.
     */
    private static boolean hasTransparentEdge(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled() || !bitmap.hasAlpha()) return false;
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width < 4 || height < 4) return false;
            // TMDB title logos can have artwork touching the edge; test the whole bitmap.
            int step = Math.max(1, Math.max(width, height) / 320);
            long transparent = 0;
            long total = 0;
            for (int y = 0; y < height; y += step) {
                for (int x = 0; x < width; x += step) {
                    total++;
                    if (Color.alpha(bitmap.getPixel(x, y)) < 245) transparent++;
                }
            }
            return total > 0 && transparent / (float) total >= 0.01f;
        } catch (RuntimeException bitmapReadError) {
            // Hardware/immutable or recycled bitmap pixel access must never crash the TV app.
            return false;
        }
    }

    private static void bindLogo(HeroHolder holder, Bitmap bitmap) {
        if (!hasTransparentEdge(bitmap)) {
            showFallbackTitle(holder);
            return;
        }
        applyLogoSize(holder, bitmap.getWidth(), bitmap.getHeight());
        holder.logo.setImageBitmap(bitmap);
        holder.logo.setVisibility(View.VISIBLE);
        holder.title.setVisibility(View.INVISIBLE);
    }

    private static void showFallbackTitleSafely(HeroHolder holder) {
        try {
            showFallbackTitle(holder);
        } catch (RuntimeException fallbackError) {
            // Last-resort text rendering; avoid throwing from Glide's callback path.
            holder.logo.setVisibility(View.INVISIBLE);
            holder.title.setVisibility(View.VISIBLE);
        }
    }

    private static void showFallbackTitle(HeroHolder holder) {
        Bitmap cached = findLogo(holder.item == null ? "" : holder.item.getTitle());
        if (cached != null && hasTransparentEdge(cached)) {
            bindLogo(holder, cached);
            return;
        }
        applyTextTitleBox(holder);
        holder.logo.setVisibility(View.INVISIBLE);
        holder.title.setVisibility(View.VISIBLE);
    }

    /** NewTV2's 80/120/200dp title-box sizing; the details block remains bottom-aligned. */
    private static void applyLogoSize(HeroHolder holder, int sourceWidth, int sourceHeight) {
        float ratio = sourceWidth / (float) Math.max(1, sourceHeight);
        int heightDp = ratio < (1f / 1.6f) ? 200 : ratio <= 1f ? 120 : 80;
        int available = holder.view.getResources().getDisplayMetrics().widthPixels - dp(holder.view.getContext(), 96);
        int maxWidth = Math.max(1, Math.min(dp(holder.view.getContext(), 300), available));
        int height = dp(holder.view.getContext(), heightDp);
        int width = Math.max(1, Math.round(height * ratio));
        if (width > maxWidth) {
            width = maxWidth;
            height = Math.max(1, Math.round(width / Math.max(ratio, 0.01f)));
        }
        ViewGroup.LayoutParams box = holder.titleBox.getLayoutParams();
        box.width = width;
        box.height = height;
        holder.titleBox.setLayoutParams(box);
        FrameLayout.LayoutParams logo = (FrameLayout.LayoutParams) holder.logo.getLayoutParams();
        logo.width = width;
        logo.height = height;
        holder.logo.setLayoutParams(logo);
    }

    /** Text fallback uses NewTV2's 120dp title box; no 300dp logo width cap is applied to text. */
    private static void applyTextTitleBox(HeroHolder holder) {
        int height = dp(holder.view.getContext(), TITLE_TEXT_HEIGHT_DP);
        ViewGroup.LayoutParams box = holder.titleBox.getLayoutParams();
        box.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        box.height = height;
        holder.titleBox.setLayoutParams(box);
        FrameLayout.LayoutParams logo = (FrameLayout.LayoutParams) holder.logo.getLayoutParams();
        logo.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        logo.height = height;
        holder.logo.setLayoutParams(logo);
        holder.title.setMaxWidth(Math.max(1, holder.view.getResources().getDisplayMetrics().widthPixels
                - dp(holder.view.getContext(), 96)));
    }

    private static String findLogoFile(String title) {
        if (TextUtils.isEmpty(title)) return "";
        TmdbArt art = TmdbStore.find(title);
        if (art == null || TextUtils.isEmpty(art.getLogo())) return "";
        File file = new File(TmdbStore.dir(), art.getLogo());
        return file.isFile() && file.length() > 0 ? file.getAbsolutePath() : "";
    }

    private void loadLocalLogo(HeroHolder holder, NewTV2HomeData.HeroItem item, String path) {
        Glide.with(holder.logo).load(new File(path))
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .dontAnimate()
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                               @NonNull Target<Drawable> target, boolean first) {
                        if (isCurrent(holder, item)) {
                            if (!TextUtils.isEmpty(item.getLogo())) loadRemoteLogo(holder, item, false);
                            else showFallbackTitle(holder);
                        }
                        return true;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, Object model,
                                                 @NonNull Target<Drawable> target,
                                                 @Nullable com.bumptech.glide.load.DataSource source,
                                                 boolean first) {
                        if (!isCurrent(holder, item)) return true;
                        Bitmap bitmap = resource instanceof BitmapDrawable ? ((BitmapDrawable) resource).getBitmap() : null;
                        if (hasTransparentEdge(bitmap)) bindLogo(holder, bitmap);
                        else if (!TextUtils.isEmpty(item.getLogo())) loadRemoteLogo(holder, item, false);
                        else showFallbackTitle(holder);
                        return true;
                    }
                }).into(holder.logo);
    }

    private static void styleAction(HeroHolder holder, boolean focused) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(focused ? Color.WHITE : 0x993C3C3C);
        background.setCornerRadius(dp(holder.view.getContext(), 6));
        holder.action.setBackground(background);
        holder.action.setTextColor(focused ? 0xFF202124 : Color.WHITE);
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class HeroHolder extends ViewHolder {
        final FrameLayout view;
        final FrameLayout titleBox;
        final ImageView logo;
        final TextView title;
        final TextView meta;
        final TextView overview;
        final TextView action;
        NewTV2HomeData.HeroItem item;

        HeroHolder(FrameLayout view, FrameLayout titleBox, ImageView logo, TextView title,
                   TextView meta, TextView overview, TextView action) {
            super(view);
            this.view = view;
            this.titleBox = titleBox;
            this.logo = logo;
            this.title = title;
            this.meta = meta;
            this.overview = overview;
            this.action = action;
        }
    }
}
