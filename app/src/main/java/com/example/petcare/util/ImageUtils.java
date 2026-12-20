package com.example.petcare.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.ImageView;

import com.example.petcare.R;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Tiện ích quản lý hình ảnh và minh họa Internal Storage (openFileOutput / openFileInput).
 */
public class ImageUtils {

    private static final String OWNER_NOTE_FILE = "owner_care_memo.txt";

    public static void bindPetImage(Context context, ImageView imageView, String imagePath) {
        if (imagePath != null && imagePath.startsWith("/")) {
            File file = new File(imagePath);
            if (file.exists()) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
                if (bmp != null) {
                    imageView.setImageBitmap(bmp);
                    return;
                }
            }
        }
        imageView.setImageResource(resolveDrawableRes(context, imagePath));
    }

    public static int resolveDrawableRes(Context context, String imageResName) {
        if (imageResName == null || imageResName.trim().isEmpty()) {
            return R.drawable.pet_logo;
        }
        int resId = context.getResources().getIdentifier(
                imageResName.trim(),
                "drawable",
                context.getPackageName()
        );
        return resId != 0 ? resId : R.drawable.pet_logo;
    }

    public static Bitmap loadScaledBitmapFromUri(Context context, Uri uri, int maxDimension) {
        try {
            InputStream boundsStream = context.getContentResolver().openInputStream(uri);
            if (boundsStream == null) return null;
            BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
            boundsOpts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, boundsOpts);
            boundsStream.close();

            int sampleSize = 1;
            while (boundsOpts.outWidth / sampleSize > maxDimension * 2
                    || boundsOpts.outHeight / sampleSize > maxDimension * 2) {
                sampleSize *= 2;
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sampleSize;
            InputStream decodeStream = context.getContentResolver().openInputStream(uri);
            if (decodeStream == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
            decodeStream.close();
            if (bmp == null) return null;
            return scaleDown(bmp, maxDimension);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Lưu ảnh đại diện thú cưng vào Internal Storage riêng tư của ứng dụng (getFilesDir()).
     */
    public static String savePetAvatarToInternal(Context context, Bitmap bitmap) {
        try {
            File dir = new File(context.getFilesDir(), "pet_avatars");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File outFile = new File(dir, "pet_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(outFile);
            scaleDown(bitmap, 600).compress(Bitmap.CompressFormat.JPEG, 85, fos);
            fos.flush();
            fos.close();
            return outFile.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Minh họa ghi file văn bản vào Internal Storage riêng theo từng tài khoản bằng openFileOutput.
     */
    public static boolean writeOwnerMemo(Context context, int userId, String text) {
        String fileName = "owner_care_memo_" + Math.max(0, userId) + ".txt";
        try (FileOutputStream fos = context.openFileOutput(fileName, Context.MODE_PRIVATE)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Minh họa đọc file văn bản từ Internal Storage riêng theo từng tài khoản bằng openFileInput.
     */
    public static String readOwnerMemo(Context context, int userId) {
        String fileName = "owner_care_memo_" + Math.max(0, userId) + ".txt";
        try (FileInputStream fis = context.openFileInput(fileName);
             BufferedReader reader = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static Bitmap scaleDown(Bitmap source, int maxDimension) {
        int w = source.getWidth();
        int h = source.getHeight();
        if (w <= maxDimension && h <= maxDimension) return source;
        float ratio = (float) w / (float) h;
        int nw = ratio > 1f ? maxDimension : Math.round(maxDimension * ratio);
        int nh = ratio > 1f ? Math.round(maxDimension / ratio) : maxDimension;
        return Bitmap.createScaledBitmap(source, Math.max(1, nw), Math.max(1, nh), true);
    }
}
