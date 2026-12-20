package com.lsy223622.NOtifyIcon;

import static org.junit.Assert.*;

import android.app.Notification;
import org.junit.Test;

public class RuleTest {
  @Test
  public void preservesExactChannelAndSignedId() {
    Rule r = new Rule("org.example.clock", "工作:日", "-7");
    Rule saved = Rule.decode(r.encode());
    assertEquals("工作:日", saved.channel);
    assertEquals("-7", saved.id);
    assertNotEquals(saved.encode(), new Rule(r.pkg, r.channel, "7").encode());
    assertNotEquals(saved.encode(), new Rule(r.pkg, "other", r.id).encode());
    assertNotEquals(saved.encode(), new Rule("org.example.timer", r.channel, r.id).encode());
  }

  @Test
  public void onlyIndividualOngoingAndServiceNotifications() {
    assertTrue(Rule.eligible(Notification.FLAG_ONGOING_EVENT));
    assertTrue(Rule.eligible(Notification.FLAG_FOREGROUND_SERVICE | Notification.FLAG_NO_CLEAR));
    assertFalse(Rule.eligible(Notification.FLAG_NO_CLEAR));
    assertFalse(Rule.eligible(Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT));
  }

  @Test
  public void excludesShelfAndAmbientDisplay() {
    assertTrue(Rule.statusBar(false, false, false, true));
    assertFalse(Rule.statusBar(false, false, false, false));
    assertFalse(Rule.statusBar(true, true, true, true));
  }
}
