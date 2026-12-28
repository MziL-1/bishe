package com.groupchat.thesis.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.groupchat.thesis.domain.entity.TaskItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskItemMapper extends BaseMapper<TaskItem> {
}
