package com.grad.cross.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.grad.cross.common.PageResult;
import com.grad.cross.common.UserContext;
import com.grad.cross.entity.SysMessage;
import com.grad.cross.entity.SysOperLog;
import com.grad.cross.mapper.SysMessageMapper;
import com.grad.cross.mapper.SysOperLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 留痕与消息：关键写操作写 sys_oper_log，需业务提醒时写 sys_message。
 * 需求 4 节要求「状态流转在同一事务内更新业务表、写状态流水和站内消息」。
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private final SysOperLogMapper operLogMapper;
    private final SysMessageMapper messageMapper;

    public void log(String module, String operType, String bizNo, String content, Long operId, String operName) {
        SysOperLog log = new SysOperLog();
        log.setModule(module);
        log.setOperType(operType);
        log.setBizNo(bizNo);
        log.setContent(content);
        log.setOperId(operId == null ? UserContext.get() == null ? null : UserContext.get().userId() : operId);
        log.setOperName(operName == null ? UserContext.realName() : operName);
        log.setOperTime(LocalDateTime.now());
        log.setIp("127.0.0.1");
        log.setResult("SUCCESS");
        operLogMapper.insert(log);
    }

    public void notify(Long receiverId, String title, String content, String msgType, String bizType, Long bizId) {
        if (receiverId == null) {
            return;
        }
        SysMessage m = new SysMessage();
        m.setReceiverId(receiverId);
        m.setTitle(title);
        m.setContent(content);
        m.setMsgType(msgType == null ? "SYSTEM" : msgType);
        m.setBizType(bizType);
        m.setBizId(bizId);
        m.setReadFlag(0);
        m.setCreateTime(LocalDateTime.now());
        messageMapper.insert(m);
    }

    /** 同角色多人都要收到提醒时用：按角色编码找接收人 */
    public void notifyRole(List<Long> receiverIds, String title, String content, String bizType, Long bizId) {
        for (Long id : receiverIds) {
            notify(id, title, content, "TODO", bizType, bizId);
        }
    }

    public PageResult<SysOperLog> page(long page, long size, String module, String keyword) {
        LambdaQueryWrapper<SysOperLog> w = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            w.eq(SysOperLog::getModule, module);
        }
        if (keyword != null && !keyword.isBlank()) {
            w.and(q -> q.like(SysOperLog::getBizNo, keyword).or().like(SysOperLog::getContent, keyword));
        }
        w.orderByDesc(SysOperLog::getOperTime);
        long total = operLogMapper.selectCount(w);
        List<SysOperLog> rows = operLogMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        return PageResult.of(total, page, size, rows);
    }
}
