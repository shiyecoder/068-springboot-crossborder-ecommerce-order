package com.grad.cross.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.grad.cross.entity.CustomsDeclaration;
import org.apache.ibatis.annotations.Mapper;

/** customs_declaration 数据访问，复杂统计走 XML 或注解 SQL。 */
@Mapper
public interface CustomsDeclarationMapper extends BaseMapper<CustomsDeclaration> {
}
