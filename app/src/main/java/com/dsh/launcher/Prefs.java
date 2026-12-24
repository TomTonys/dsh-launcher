package com.dsh.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 配置存储：内网地址、外网地址、管理页面地址、当前使用的网络模式。
 *
 * 规则（与产品需求一致）：
 *  - 内网地址、外网地址是两个独立设置项；
 *  - 只有两者都填了，才允许在内网/外网之间切换；
 *  - 管理页面地址为空时，不显示管理入口；默认值是「当前 DSH 地址 + /admin」。
 */
public final class Prefs {

    private static final String FILE = "dsh_launcher_prefs";

    private static final String KEY_LAN = "lan_url";
    private static final String KEY_WAN = "wan_url";
    private static final String KEY_ADMIN = "admin_url";
    private static final String KEY_MODE = "net_mode"; // "lan" | "wan"

    public static final String MODE_LAN = "lan";
    public static final String MODE_WAN = "wan";

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        this.sp = ctx.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---------- 地址 ----------

    public String getLanUrl() {
        return sp.getString(KEY_LAN, "");
    }

    public void setLanUrl(String url) {
        sp.edit().putString(KEY_LAN, normalize(url)).apply();
    }

    public String getWanUrl() {
        return sp.getString(KEY_WAN, "");
    }

    public void setWanUrl(String url) {
        sp.edit().putString(KEY_WAN, normalize(url)).apply();
    }

    /** 用户显式填的管理页面地址；为空表示"未设置"，界面不显示管理入口。 */
    public String getAdminUrl() {
        return sp.getString(KEY_ADMIN, "");
    }

    public void setAdminUrl(String url) {
        sp.edit().putString(KEY_ADMIN, normalize(url)).apply();
    }

    // ---------- 模式 ----------

    public String getMode() {
        String m = sp.getString(KEY_MODE, MODE_LAN);
        if (!MODE_WAN.equals(m)) m = MODE_LAN;
        // 如果当前模式对应的地址是空的（比如用户清空了外网地址），退回内网
        if (MODE_WAN.equals(m) && getWanUrl().isEmpty() && !getLanUrl().isEmpty()) {
            m = MODE_LAN;
        }
        return m;
    }

    public void setMode(String mode) {
        if (!canSwitch()) return; // 没填齐两个地址时禁止切换
        sp.edit().putString(KEY_MODE, MODE_WAN.equals(mode) ? MODE_WAN : MODE_LAN).apply();
    }

    /** 内部使用：只填了一个地址时直接指定模式（不走 canSwitch 检查）。 */
    void forceMode(String mode) {
        sp.edit().putString(KEY_MODE, MODE_WAN.equals(mode) ? MODE_WAN : MODE_LAN).apply();
    }

    /** 两个地址都填了才支持切换。 */
    public boolean canSwitch() {
        return !getLanUrl().isEmpty() && !getWanUrl().isEmpty();
    }

    public boolean isLan() {
        return MODE_LAN.equals(getMode());
    }

    public String getActiveUrl() {
        return isLan() ? getLanUrl() : getWanUrl();
    }

    /** 另一个模式对应的地址（用于提示 / 切换）。 */
    public String getOtherUrl() {
        return isLan() ? getWanUrl() : getLanUrl();
    }

    public String getOtherModeLabel() {
        return isLan() ? "外网" : "内网";
    }

    public String getModeLabel() {
        return isLan() ? "内网" : "外网";
    }

    // ---------- 管理页 ----------

    /**
     * 管理页面是否可用：用户填了管理地址，或者（默认规则）主地址存在时默认拼 /admin。
     * 需求原文：「默认是dsh地址后面加/admin，可设置，当未设置dsh管理页面时，不显示管理界面」
     *  → 默认拼 /admin；如果用户在设置里把管理地址清空 = 未设置 → 不显示。
     */
    public boolean hasAdmin() {
        return !getAdminUrl().isEmpty();
    }

    public String getAdminEntryUrl() {
        if (!hasAdmin()) return null;
        return getAdminUrl();
    }

    /**
     * 首次启动时：管理地址默认为「当前主地址 + /admin」。
     * 只有在用户从未改过管理地址（不存在 key）时才自动填默认值。
     */
    public void ensureAdminDefault() {
        if (!sp.contains(KEY_ADMIN)) {
            String base = getActiveUrl();
            if (!base.isEmpty()) {
                sp.edit().putString(KEY_ADMIN, normalize(base) + "/admin").apply();
            }
        }
    }

    // ---------- 工具 ----------

    /**
     * 规范化地址：去掉首尾空白；没有协议就补 http://；去掉末尾斜杠。
     * 返回空串表示"空"。
     */
    public static String normalize(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.isEmpty()) return "";
        if (!u.contains("://")) {
            u = "http://" + u;
        }
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    /** 主地址 + 路径 拼接（用于默认管理页、或任何相对路径）。 */
    public static String join(String base, String path) {
        if (base == null || base.isEmpty()) return "";
        String b = normalize(base);
        if (path == null || path.isEmpty()) return b;
        if (!path.startsWith("/")) path = "/" + path;
        return b + path;
    }
}
