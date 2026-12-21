package com.b9lounge.security;

/**
 * Permission code constants. Every protected endpoint uses
 * {@code @PreAuthorize("hasAuthority(Perms.X)")} so permissions are enforced server-side.
 */
public final class Perms {
    private Perms() {}

    public static final String DASHBOARD_VIEW = "PERM_DASHBOARD_VIEW";
    public static final String FLOOR_VIEW = "PERM_FLOOR_VIEW";
    public static final String FLOOR_MANAGE = "PERM_FLOOR_MANAGE";
    public static final String TABLE_MANAGE = "PERM_TABLE_MANAGE";
    public static final String TABLE_SESSION_MANAGE = "PERM_TABLE_SESSION_MANAGE";
    public static final String QR_MANAGE = "PERM_QR_MANAGE";
    public static final String RESERVATION_VIEW = "PERM_RESERVATION_VIEW";
    public static final String RESERVATION_CREATE = "PERM_RESERVATION_CREATE";
    public static final String RESERVATION_MANAGE = "PERM_RESERVATION_MANAGE";
    public static final String CUSTOMER_VIEW = "PERM_CUSTOMER_VIEW";
    public static final String CUSTOMER_MANAGE = "PERM_CUSTOMER_MANAGE";
    public static final String MENU_VIEW = "PERM_MENU_VIEW";
    public static final String MENU_MANAGE = "PERM_MENU_MANAGE";
    public static final String ORDER_VIEW = "PERM_ORDER_VIEW";
    public static final String ORDER_CREATE = "PERM_ORDER_CREATE";
    public static final String ORDER_MANAGE = "PERM_ORDER_MANAGE";
    public static final String ORDER_CANCEL = "PERM_ORDER_CANCEL";
    public static final String ORDER_COMP_APPROVE = "PERM_ORDER_COMP_APPROVE";
    public static final String KITCHEN_VIEW = "PERM_KITCHEN_VIEW";
    public static final String KITCHEN_MANAGE = "PERM_KITCHEN_MANAGE";
    public static final String BAR_VIEW = "PERM_BAR_VIEW";
    public static final String BAR_MANAGE = "PERM_BAR_MANAGE";
    public static final String BAR_AGE_VERIFY = "PERM_BAR_AGE_VERIFY";
    public static final String POS_ACCESS = "PERM_POS_ACCESS";
    public static final String BILLING_MANAGE = "PERM_BILLING_MANAGE";
    public static final String PAYMENT_MANAGE = "PERM_PAYMENT_MANAGE";
    public static final String REFUND_MANAGE = "PERM_REFUND_MANAGE";
    public static final String DISCOUNT_APPLY = "PERM_DISCOUNT_APPLY";
    public static final String INVENTORY_VIEW = "PERM_INVENTORY_VIEW";
    public static final String INVENTORY_MANAGE = "PERM_INVENTORY_MANAGE";
    public static final String SUPPLIER_VIEW = "PERM_SUPPLIER_VIEW";
    public static final String SUPPLIER_MANAGE = "PERM_SUPPLIER_MANAGE";
    public static final String PURCHASE_MANAGE = "PERM_PURCHASE_MANAGE";
    public static final String STAFF_VIEW = "PERM_STAFF_VIEW";
    public static final String STAFF_MANAGE = "PERM_STAFF_MANAGE";
    public static final String SHIFT_MANAGE = "PERM_SHIFT_MANAGE";
    public static final String CASH_REGISTER_MANAGE = "PERM_CASH_REGISTER_MANAGE";
    public static final String EXPENSE_MANAGE = "PERM_EXPENSE_MANAGE";
    public static final String REPORT_VIEW = "PERM_REPORT_VIEW";
    public static final String ANALYTICS_VIEW = "PERM_ANALYTICS_VIEW";
    public static final String FEEDBACK_VIEW = "PERM_FEEDBACK_VIEW";
    public static final String FEEDBACK_MANAGE = "PERM_FEEDBACK_MANAGE";
    public static final String NOTIFICATION_VIEW = "PERM_NOTIFICATION_VIEW";
    public static final String SETTINGS_VIEW = "PERM_SETTINGS_VIEW";
    public static final String SETTINGS_MANAGE = "PERM_SETTINGS_MANAGE";
    public static final String USER_VIEW = "PERM_USER_VIEW";
    public static final String USER_MANAGE = "PERM_USER_MANAGE";
    public static final String ROLE_MANAGE = "PERM_ROLE_MANAGE";
    public static final String AUDIT_VIEW = "PERM_AUDIT_VIEW";
}
