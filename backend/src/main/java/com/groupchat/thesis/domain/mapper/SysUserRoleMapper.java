package com.groupchat.thesis.domain.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** sys_user_role 关联表（用户 ↔ 角色）的查询/写入。 */
@Mapper
public interface SysUserRoleMapper {

  @Select(
      "SELECT r.code FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id "
          + "WHERE ur.user_id = #{userId} ORDER BY r.code")
  List<String> findRoleCodes(@Param("userId") Long userId);

  @Insert(
      "INSERT IGNORE INTO sys_user_role (user_id, role_id) "
          + "SELECT #{userId}, id FROM sys_role WHERE code = #{roleCode}")
  int insertUserRole(@Param("userId") Long userId, @Param("roleCode") String roleCode);

  @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
  int deleteByUserId(@Param("userId") Long userId);
}
