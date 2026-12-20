package com.example.petcare.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;
import android.widget.ImageView;

import com.example.petcare.R;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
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
            Bitmap rotated = fixOrientation(context, uri, bmp);
            return scaleDown(rotated, maxDimension);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap fixOrientation(Context context, Uri uri, Bitmap bitmap) {
        try (InputStream exifStream = context.getContentResolver().openInputStream(uri)) {
            if (exifStream == null) return bitmap;
            ExifInterface exif = new ExifInterface(exifStream);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270);
            else return bitmap;
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (Exception e) {
            return bitmap;
        }
    }

    public static String bitmapToBase64Jpeg(Bitmap bitmap, int maxDimension, int quality) {
        if (bitmap == null) return "";
        Bitmap scaled = scaleDown(bitmap, maxDimension);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    public static void bindOwnerAvatar(Context context, ImageView imageView, String avatarPath) {
        if (avatarPath != null && avatarPath.startsWith("/")) {
            File file = new File(avatarPath);
            if (file.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bmp != null) {
                    imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    imageView.setImageBitmap(bmp);
                    return;
                }
            }
        }
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setImageResource(R.drawable.user_avatar);
    }

    public static String saveOwnerAvatarToInternal(Context context, int userId, Bitmap bitmap) {
        try {
            File dir = new File(context.getFilesDir(), "owner_avatars");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File outFile = new File(dir, "owner_" + Math.max(1, userId) + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                scaleDown(bitmap, 512).compress(Bitmap.CompressFormat.JPEG, 88, fos);
                fos.flush();
            }
            return outFile.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }

    public static void deleteOwnerAvatarFile(Context context, int userId) {
        try {
            File outFile = new File(new File(context.getFilesDir(), "owner_avatars"),
                    "owner_" + Math.max(1, userId) + ".jpg");
            if (outFile.exists()) {
                outFile.delete();
            }
        } catch (Exception ignored) {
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
