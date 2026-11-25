package com.grad.cross.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.grad.cross.common.BizException;
import com.grad.cross.common.PageResult;
import com.grad.cross.common.UserContext;
import com.grad.cross.entity.SysDictData;
import com.grad.cross.entity.SysDictType;
import com.grad.cross.entity.SysMessage;
import com.grad.cross.entity.SysNotice;
import com.grad.cross.mapper.SysDictDataMapper;
import com.grad.cross.mapper.SysDictTypeMapper;
import com.grad.cross.mapper.SysMessageMapper;
import com.grad.cross.mapper.SysNoticeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 元数据服务：字典、公告、站内消息。
 *
 * 需求 6.1：状态枚举同时在字段说明与字典表维护，禁止前后端各自硬编码 ——
 * 因此所有状态文案都从字典接口取（前端只做兜底映射）。
 */
@Service
@RequiredArgsConstructor
public class MetaService {

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;
    private final SysNoticeMapper noticeMapper;
    private final SysMessageMapper messageMapper;

    /** 一次性返回全部字典，前端启动时缓存，避免每个下拉都请求一次 */
    public Map<String, List<Map<String, Object>>> allDicts() {
        List<SysDictData> all = dictDataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getStatus, 1).orderByAsc(SysDictData::getDictType)
                .orderByAsc(SysDictData::getSortNo));
        return all.stream().collect(Collectors.groupingBy(SysDictData::getDictType, LinkedHashMap::new,
                Collectors.mapping(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("label", d.getDictLabel());
                    m.put("value", d.getDictCode());
                    m.put("sort", d.getSortNo());
                    return m;
                }, Collectors.toList())));
    }

    public List<SysDictType> dictTypes() {
        return dictTypeMapper.selectList(new LambdaQueryWrapper<SysDictType>()
                .orderByAsc(SysDictType::getId));
    }

    public List<SysDictData> dictData(String type) {
        return dictDataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, type).orderByAsc(SysDictData::getSortNo));
    }

    /** 判断字典项是否存在，海关编码校验要用 */
    public boolean dictContains(String type, String code) {
        return dictDataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, type).eq(SysDictData::getDictCode, code)
                .eq(SysDictData::getStatus, 1)) > 0;
    }

    public List<SysNotice> notices() {
        return noticeMapper.selectList(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getStatus, 1).orderByDesc(SysNotice::getPublishTime).last("limit 10"));
    }

    public PageResult<SysMessage> myMessages(long page, long size, Integer readFlag) {
        Long uid = UserContext.get().userId();
        LambdaQueryWrapper<SysMessage> w = new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getReceiverId, uid);
        if (readFlag != null) {
            w.eq(SysMessage::getReadFlag, readFlag);
        }
        w.orderByDesc(SysMessage::getCreateTime);
        long total = messageMapper.selectCount(w);
        return PageResult.of(total, page, size,
                messageMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size)));
    }

    public long unreadCount() {
        return messageMapper.selectCount(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getReceiverId, UserContext.get().userId())
                .eq(SysMessage::getReadFlag, 0));
    }

    public void readMessage(Long id) {
        SysMessage m = messageMapper.selectById(id);
        if (m == null || !m.getReceiverId().equals(UserContext.get().userId())) {
            throw new BizException(4003, "无权操作该消息");
        }
        m.setReadFlag(1);
        messageMapper.updateById(m);
    }

    public void readAll() {
        SysMessage m = new SysMessage();
        m.setReadFlag(1);
        messageMapper.update(m, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysMessage>()
                .eq(SysMessage::getReceiverId, UserContext.get().userId())
                .eq(SysMessage::getReadFlag, 0));
    }

    public void publishNotice(String title, String content) {
        SysNotice n = new SysNotice();
        n.setTitle(title);
        n.setContent(content);
        n.setPublishTime(LocalDateTime.now());
        n.setStatus(1);
        n.setCreateBy(UserContext.get().userId());
        noticeMapper.insert(n);
    }
}
