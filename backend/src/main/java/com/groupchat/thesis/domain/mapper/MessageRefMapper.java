package com.groupchat.thesis.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.groupchat.thesis.domain.entity.MessageRef;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MessageRefMapper extends BaseMapper<MessageRef> {
}
