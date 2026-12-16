package com.candy.tools;

/** 唤醒锁权限：appops WAKE_LOCK。 */
public class WakeLockActivity extends ClipboardActivity {

    @Override
    protected String[] ops() {
        return new String[]{"WAKE_LOCK"};
    }

    /** 允许 = 开锁。 */
    @Override
    protected int iconAllow() {
        return SwapBar.ICON_LOCK_OPEN;
    }

    /** 禁止 = 上锁。 */
    @Override
    protected int iconDeny() {
        return SwapBar.ICON_LOCK_CLOSED;
    }
}
