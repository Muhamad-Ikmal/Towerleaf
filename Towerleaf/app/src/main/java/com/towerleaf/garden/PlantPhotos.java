package com.towerleaf.garden;

import android.graphics.*;
import android.util.LruCache;
import android.widget.*;

import java.io.*;
import java.util.concurrent.*;

/** Offline photos ship with the app. Extra plant images are fetched on worker threads. */
final class PlantPhotos {
    private final MainActivity a;
    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private final LruCache<Long, Bitmap> cache = new LruCache<>(24);
    private boolean closed;

    PlantPhotos(MainActivity activity) {
        a = activity;
    }

    void close() {
        closed = true;
        workers.shutdownNow();
        cache.evictAll();
    }

    void add(LinearLayout parent, Plant plant, int width, int height) {
        ImageView photo = new ImageView(a);
        photo.setContentDescription(plant.name);
        photo.setBackground(a.shape(Views.SOFT, 14, 0));
        photo.setClipToOutline(true);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImageResource(R.drawable.leaf);
        parent.addView(photo, width < 0 ? -1 : a.dp(width), a.dp(height));
        Bitmap old = cache.get(plant.id);
        if (old != null) {
            photo.setImageBitmap(old);
            return;
        }
        if (!plant.source.isEmpty()) {
            try (InputStream in = a.getAssets().open("plants/" + plant.id + ".jpg")) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                Bitmap b = BitmapFactory.decodeStream(in, null, options);
                if (b != null) {
                    show(photo, plant.id, b);
                    return;
                }
            } catch (IOException ignored) {
            }
        }
        if (plant.url.isEmpty()) return;
        workers.submit(
                () -> {
                    try {
                        File path =
                                new File(
                                        a.getCacheDir(),
                                        "plant-" + plant.id + "-" + plant.url.hashCode() + ".jpg");
                        Bitmap bitmap = BitmapFactory.decodeFile(path.getAbsolutePath());
                        if (bitmap == null) {
                            byte[] bytes = PlantIndex.read(plant.url, 3000000);
                            BitmapFactory.Options opts = new BitmapFactory.Options();
                            opts.inJustDecodeBounds = true;
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                            if (opts.outWidth > 1600
                                    || opts.outHeight > 1600
                                    || opts.outWidth <= 0
                                    || opts.outHeight <= 0) return;
                            bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                            if (bitmap == null) return;
                            try (FileOutputStream out = new FileOutputStream(path)) {
                                out.write(bytes);
                            } catch (IOException ignored) {
                                /* Show it even if the disk cache is full. */
                            }
                        }
                        Bitmap ready = bitmap;
                        a.runOnUiThread(() -> show(photo, plant.id, ready));
                    } catch (IOException ignored) {
                        /* Keep the placeholder when offline. */
                    }
                });
    }

    private void show(ImageView photo, long id, Bitmap b) {
        if (closed) return;
        cache.put(id, b);
        photo.setImageBitmap(b);
    }
}
