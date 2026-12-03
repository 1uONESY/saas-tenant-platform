package com.luonesy.saas.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.luonesy.saas.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    /**
     * 查询某个用户拥有的角色。
     * sys_user_role 无 tenant_id，已在插件里 ignoreTable；
     * sys_role 会被插件自动加 r.tenant_id = 当前租户。
     */
    @Select("""
            SELECT r.*
            FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.status = 1
            """)
    List<SysRole> selectByUserId(@Param("userId") Long userId);
}
