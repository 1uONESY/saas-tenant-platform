package com.luonesy.saas.service;

import com.luonesy.saas.dto.MenuNode;
import com.luonesy.saas.entity.SysMenu;
import com.luonesy.saas.entity.SysRole;
import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.mapper.SysMenuMapper;
import com.luonesy.saas.mapper.SysRoleMapper;
import com.luonesy.saas.mapper.SysUserMapper;
import com.luonesy.saas.security.LoginUser;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 登录用户的角色、权限点、菜单树加载。
 * 调用前必须已经设置 TenantContext，否则角色表不会被租户过滤。
 */
@Service
public class PermissionService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;

    public PermissionService(SysUserMapper userMapper, SysRoleMapper roleMapper, SysMenuMapper menuMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
    }

    /** 组装当前请求的登录用户快照，用户不存在返回 null */
    public LoginUser load(Long userId, Long tenantId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        List<SysRole> roles = roleMapper.selectByUserId(userId);
        Set<String> perms = menuMapper.selectByUserId(userId).stream()
                .map(SysMenu::getPermCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        loginUser.setTenantId(tenantId);
        loginUser.setDeptId(user.getDeptId());
        loginUser.setUsername(user.getUsername());
        loginUser.setPerms(perms);
        // 多角色取最宽数据范围：数值越小范围越大
        loginUser.setDataScope(roles.stream()
                .map(SysRole::getDataScope)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .min()
                .orElse(4));
        return loginUser;
    }

    public List<SysMenu> menusOf(Long userId) {
        return menuMapper.selectByUserId(userId);
    }

    public List<String> roleNames(Long userId) {
        return roleMapper.selectByUserId(userId).stream().map(SysRole::getName).toList();
    }

    /** 把扁平菜单列表拼成树；父节点不在结果集中的当作根节点 */
    public List<MenuNode> menuTree(Long userId) {
        List<SysMenu> menus = menusOf(userId);
        Map<Long, MenuNode> nodes = new LinkedHashMap<>();
        for (SysMenu m : menus) {
            nodes.put(m.getId(), MenuNode.of(m.getId(), m.getParentId(), m.getName(),
                    m.getPermCode(), m.getType(), m.getPath(), m.getSort()));
        }
        List<MenuNode> roots = new ArrayList<>();
        for (MenuNode node : nodes.values()) {
            MenuNode parent = node.parentId() == null ? null : nodes.get(node.parentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.children().add(node);
            }
        }
        return roots;
    }
}
