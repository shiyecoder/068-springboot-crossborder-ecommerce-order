package com.grad.cross.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.grad.cross.entity.ReturnPackage;
import org.apache.ibatis.annotations.Mapper;

/** return_package 数据访问，复杂统计走 XML 或注解 SQL。 */
@Mapper
public interface ReturnPackageMapper extends BaseMapper<ReturnPackage> {
}
