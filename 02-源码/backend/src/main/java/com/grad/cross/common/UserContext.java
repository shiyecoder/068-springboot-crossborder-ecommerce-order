package com.grad.cross.common;

/**
 * 当前登录用户上下文。由 JWT 过滤器写入，Controller / Service 只读。
 * 数据范围按需求文档第 2 节三层控制：全部 / 本部门 / 本人。
 */
public class UserContext {

    public record CurrentUser(Long userId, String username, String realName, String roleCode,
                              Long roleId, String orgName, String dataScope) {
    }

    /** 角色编码，与 sys_role.role_code 一致（需求第 2 节 6 个角色 + 门户买家） */
    public static final String ROLE_ADMIN = "admin";            // 系统管理员
    public static final String ROLE_OPERATOR = "operator";      // 运营专员
    public static final String ROLE_WAREHOUSE = "warehouse";    // 仓库管理员
    public static final String ROLE_CUSTOMS = "customs";        // 报关专员
    public static final String ROLE_FINANCE = "finance";        // 财务人员
    public static final String ROLE_LOGISTICS = "logistics";    // 物流跟单员
    public static final String ROLE_BUYER = "buyer";            // 普通用户（门户）

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    /** 请求结束必须清理，避免线程复用把上一个用户的身份带到下一次请求 */
    public static void clear() {
        HOLDER.remove();
    }

    public static Long userId() {
        CurrentUser u = HOLDER.get();
        return u == null ? null : u.userId();
    }

    public static String username() {
        CurrentUser u = HOLDER.get();
        return u == null ? "" : u.username();
    }

    public static String realName() {
        CurrentUser u = HOLDER.get();
        return u == null ? "" : u.realName();
    }

    public static String roleCode() {
        CurrentUser u = HOLDER.get();
        return u == null ? "" : u.roleCode();
    }

    public static Long roleId() {
        CurrentUser u = HOLDER.get();
        return u == null ? null : u.roleId();
    }

    public static String orgName() {
        CurrentUser u = HOLDER.get();
        return u == null ? "" : u.orgName();
    }

    public static String dataScope() {
        CurrentUser u = HOLDER.get();
        return u == null ? "本人" : u.dataScope();
    }

    public static boolean isAdmin() {
        return ROLE_ADMIN.equals(roleCode());
    }

    /** 运营专员（管理员可兜底） */
    public static boolean isOperator() {
        return ROLE_OPERATOR.equals(roleCode()) || isAdmin();
    }

    public static boolean isWarehouse() {
        return ROLE_WAREHOUSE.equals(roleCode()) || isAdmin();
    }

    public static boolean isCustoms() {
        return ROLE_CUSTOMS.equals(roleCode()) || isAdmin();
    }

    public static boolean isFinance() {
        return ROLE_FINANCE.equals(roleCode()) || isAdmin();
    }

    public static boolean isLogistics() {
        return ROLE_LOGISTICS.equals(roleCode()) || isAdmin();
    }

    public static boolean isBuyer() {
        return ROLE_BUYER.equals(roleCode());
    }

    /** 是否属于运营/关务/仓配等内部角色 */
    public static boolean isInternal() {
        return !isBuyer();
    }
}
