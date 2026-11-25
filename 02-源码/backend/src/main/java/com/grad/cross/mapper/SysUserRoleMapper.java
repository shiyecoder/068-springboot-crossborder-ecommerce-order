package com.grad.cross.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.grad.cross.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;

/** sys_user_role 数据访问，复杂统计走 XML 或注解 SQL。 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {
}
