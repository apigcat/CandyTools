package com.candy.tools;

/** 网络唤醒锁：appops RUN_ANY_IN_BACKGROUND。 */
public class NetworkWakeActivity extends ClipboardActivity {

    @Override
    protected String[] ops() {
        return new String[]{"RUN_ANY_IN_BACKGROUND"};
    }

    /** 允许 = 联网。 */
    @Override
    protected int iconAllow() {
        return SwapBar.ICON_WIFI;
    }

    /** 禁止 = 断网。 */
    @Override
    protected int iconDeny() {
        return SwapBar.ICON_WIFI_OFF;
    }
}
