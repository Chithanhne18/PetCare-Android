package com.example.petcare.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.widget.Toast;

/**
 * BroadcastReceiver lắng nghe trạng thái kết nối Internet (theo demo The Weather API).
 */
public class NetworkChangeReceiver extends BroadcastReceiver {

    private boolean isFirstReceive = true;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (isFirstReceive) {
            isFirstReceive = false;
            return;
        }
        if (isNetworkAvailable(context)) {
            Toast.makeText(context, "Đã có kết nối Internet trở lại", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(context, "Mất mạng Internet - Dữ liệu thú cưng vẫn dùng bình thường", Toast.LENGTH_SHORT).show();
        }
    }

    public static boolean isNetworkAvailable(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        );
    }
}
