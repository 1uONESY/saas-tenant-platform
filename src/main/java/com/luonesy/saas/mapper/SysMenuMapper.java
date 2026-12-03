package com.luonesy.saas.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.luonesy.saas.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /**
     * 用户 -> 角色 -> 菜单/权限点。
     * sys_menu / sys_role_menu / sys_user_role 都已 ignoreTable，
     * sys_role 由插件补 tenant_id，保证不串租户。
     */
    @Select("""
            SELECT DISTINCT m.*
            FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            JOIN sys_role r        ON r.id = rm.role_id
            JOIN sys_user_role ur  ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.status = 1
            ORDER BY m.sort
            """)
    List<SysMenu> selectByUserId(@Param("userId") Long userId);
}
