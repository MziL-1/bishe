package com.groupchat.thesis.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.groupchat.thesis.domain.entity.Defect;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DefectMapper extends BaseMapper<Defect> {
}
