package com.grad.cross.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.grad.cross.entity.CrossOrder;
import org.apache.ibatis.annotations.Mapper;

/** cross_order 数据访问，复杂统计走 XML 或注解 SQL。 */
@Mapper
public interface CrossOrderMapper extends BaseMapper<CrossOrder> {
}
