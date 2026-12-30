package com.towerleaf.garden;

import static android.view.ViewGroup.LayoutParams.*;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;

import java.io.InputStream;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Lightweight view factory for the garden screens and their native editing dialogs. */
abstract class Views extends Activity {
    static final int INK = 0xff173f32,
            GREEN = 0xff1a6549,
            SOFT = 0xffe4f3e5,
            MUTE = 0xff536b60,
            WHITE = 0xffffffff,
            LINE = 0xffd9e5da,
            BG = 0xfff5f8f3,
            GOLD = 0xff805114,
            SAND = 0xfffcf0d6;
    static DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.UK);
    Typeface normal, bold, serif;
    Bitmap[] art = new Bitmap[3];

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        DATE = Lang.date();
        normal = Typeface.createFromAsset(getAssets(), "DMSans_400Regular.ttf");
        bold = Typeface.createFromAsset(getAssets(), "DMSans_700Bold.ttf");
        serif = Typeface.createFromAsset(getAssets(), "Fraunces_400Regular.ttf");
        try (InputStream in = getAssets().open("towers.png")) {
            Bitmap sheet = BitmapFactory.decodeStream(in);
            int w = sheet.getWidth() / 3;
            for (int i = 0; i < 3; i++)
                art[i] = Bitmap.createBitmap(sheet, w * i, 0, w, sheet.getHeight());
            sheet.recycle();
        } catch (Exception ignored) {
            /* Resource fallback below. */
        }
    }

    int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    LinearLayout stack() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return v;
    }

    LinearLayout row() {
        LinearLayout r = stack();
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    void flex(LinearLayout parent, View item) {
        parent.addView(item, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
    }

    void gap(LinearLayout p, int size) {
        p.addView(new Space(this), dp(size), dp(size));
    }

    void pad(View v, int x, int y) {
        v.setPadding(dp(x), dp(y), dp(x), dp(y));
    }

    LinearLayout card(LinearLayout p) {
        LinearLayout c = stack();
        c.setBackground(shape(WHITE, 20, LINE));
        pad(c, 16, 14);
        p.addView(c);
        gap(p, 12);
        return c;
    }

    TextView text(String s, int size, int color, Typeface font) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTypeface(font);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(Lang.current == 3);
        v.setLineSpacing(dp(2), 1);
        return v;
    }

    TextView small(String s) {
        return text(s, 14, MUTE, normal);
    }

    TextView strong(String s) {
        return text(s, 16, INK, bold);
    }

    TextView title(String s) {
        return text(s, 25, INK, serif);
    }

    void paragraph(LinearLayout p, String s) {
        gap(p, 6);
        p.addView(small(s));
    }

    void section(LinearLayout p, String s) {
        gap(p, 12);
        p.addView(title(s));
        gap(p, 12);
    }

    Button button(String s, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(s);
        b.setTypeface(bold);
        b.setTextSize(Lang.current == 3 ? 13 : 14);
        b.setTextColor(primary ? WHITE : GREEN);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(46));
        b.setMinimumHeight(dp(46));
        b.setBackground(
                new RippleDrawable(
                        android.content.res.ColorStateList.valueOf(0x2298b7a2),
                        shape(primary ? GREEN : SOFT, 13, 0),
                        null));
        pad(b, 10, 9);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void action(LinearLayout p, String label, boolean primary, Runnable call) {
        gap(p, 10);
        p.addView(button(label, primary, call), MATCH_PARENT, WRAP_CONTENT);
    }

    void pair(LinearLayout p, View first, View second) {
        LinearLayout r = row();
        flex(r, first);
        gap(r, 9);
        flex(r, second);
        p.addView(r);
    }

    void image(LinearLayout p, int index, int height) {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (index >= 0 && art[index] != null) v.setImageBitmap(art[index]);
        else v.setImageResource(R.drawable.leaf);
        p.addView(v, dp(height / 2), dp(height));
    }

    void toast(String msg) {
        Toast.makeText(this, Lang.t(msg), Toast.LENGTH_SHORT).show();
    }

    static String val(EditText e) {
        return e.getText().toString().trim();
    }

    int number(EditText e, int max) {
        int value;
        try {
            value = Integer.parseInt(val(e));
        } catch (Exception ex) {
            value = 0;
        }
        if (value < 1 || value > max)
            throw new IllegalArgumentException(
                    Lang.t("Enter a whole number from 1 to ") + max + ".");
        return value;
    }

    String volume(EditText e) {
        if (val(e).isEmpty()) return "";
        String raw = val(e).replace(',', '.');
        double x;
        try {
            x = Double.parseDouble(raw);
        } catch (Exception ex) {
            x = -1;
        }
        if (!Double.isFinite(x) || x < 0 || x > 9999)
            throw new IllegalArgumentException(
                    Lang.t("Enter litres from 0 to 9999 or leave blank."));
        return raw;
    }

    interface Submission {
        void run();
    }

    final class Form {
        LinearLayout body = stack();
        AlertDialog dialog;

        Form() {
            pad(body, 21, 12);
        }

        void hint(String s) {
            paragraph(body, s);
        }

        EditText input(String label, String initial, int type) {
            gap(body, 12);
            TextView caption = small(label);
            body.addView(caption);
            EditText field = new EditText(Views.this);
            field.setId(View.generateViewId());
            caption.setLabelFor(field.getId());
            field.setSingleLine(true);
            field.setInputType(type);
            field.setTextColor(INK);
            field.setTypeface(normal);
            field.setTextSize(16);
            field.setMinHeight(dp(48));
            field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(65)});
            field.setText(initial);
            body.addView(field);
            return field;
        }

        Button date(String label, LocalDate value) {
            gap(body, 10);
            body.addView(small(label));
            Button b = button(value.format(DATE), false, () -> {});
            b.setTag(value);
            b.setOnClickListener(
                    v -> {
                        LocalDate old = (LocalDate) b.getTag();
                        new DatePickerDialog(
                                        Views.this,
                                        (picker, y, m, d) -> {
                                            LocalDate chosen = LocalDate.of(y, m + 1, d);
                                            b.setTag(chosen);
                                            b.setText(chosen.format(DATE));
                                        },
                                        old.getYear(),
                                        old.getMonthValue() - 1,
                                        old.getDayOfMonth())
                                .show();
                    });
            body.addView(b, MATCH_PARENT, WRAP_CONTENT);
            return b;
        }

        Button time(String label, String time) {
            gap(body, 10);
            body.addView(small(label));
            Button b = button(time, false, () -> {});
            b.setOnClickListener(
                    v -> {
                        LocalTime old = LocalTime.parse(b.getText());
                        new TimePickerDialog(
                                        Views.this,
                                        (picker, h, m) -> b.setText(LocalTime.of(h, m).toString()),
                                        old.getHour(),
                                        old.getMinute(),
                                        true)
                                .show();
                    });
            body.addView(b, MATCH_PARENT, WRAP_CONTENT);
            return b;
        }

        void show(String title, String positive, Submission submit) {
            ScrollView sv = new ScrollView(Views.this);
            sv.addView(body);
            dialog =
                    new AlertDialog.Builder(Views.this)
                            .setTitle(title)
                            .setView(sv)
                            .setNegativeButton(Lang.t("Cancel"), null)
                            .setPositiveButton(positive, null)
                            .create();
            dialog.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(
                            v -> {
                                try {
                                    submit.run();
                                    dialog.dismiss();
                                } catch (IllegalArgumentException e) {
                                    toast(e.getMessage());
                                } catch (android.database.sqlite.SQLiteConstraintException e) {
                                    toast(Lang.t("Check the tower name and capacity."));
                                }
                            });
        }
    }

    void confirm(String title, String message, String label, Runnable action) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(Lang.t("Cancel"), null)
                .setPositiveButton(label, (d, w) -> action.run())
                .show();
    }
}
