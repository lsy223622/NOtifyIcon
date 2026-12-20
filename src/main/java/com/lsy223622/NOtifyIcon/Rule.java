package com.lsy223622.NOtifyIcon;

import android.app.Notification;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class Rule {
  final String pkg, channel, id;

  Rule(String p, String c, String i) {
    if (!p.matches("[a-zA-Z][a-zA-Z0-9_.]*")
        || (!i.isEmpty() && !Integer.toString(Integer.parseInt(i)).equals(i)))
      throw new IllegalArgumentException();
    pkg = p;
    channel = c;
    id = i;
  }

  String encode() {
    return pkg
        + ":"
        + Base64.getEncoder().encodeToString(channel.getBytes(StandardCharsets.UTF_8))
        + ":"
        + id;
  }

  static Rule decode(String s) {
    String[] a = s.split(":", -1);
    if (a.length != 3) throw new IllegalArgumentException();
    return new Rule(
        a[0], new String(Base64.getDecoder().decode(a[1]), StandardCharsets.UTF_8), a[2]);
  }

  static final String ACTION = "com.lsy223622.NOtifyIcon.LIST";
  static final String PERMISSION = "com.lsy223622.NOtifyIcon.QUERY";

  static boolean eligible(int flags) {
    return (flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0
        && (flags & Notification.FLAG_GROUP_SUMMARY) == 0;
  }

  static boolean statusBar(boolean ambient, boolean dismissed, boolean replied, boolean pulsing) {
    return !ambient && !dismissed && !replied && pulsing;
  }
}
