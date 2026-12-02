package com.luonesy.saas.controller;

import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.service.SysUserService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users")
public class SysUserController {

    private final SysUserService userService;

    public SysUserController(SysUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<SysUser> list() {
        return userService.list();
    }

    @GetMapping("/{id}")
    public SysUser getById(@PathVariable Long id) {
        return userService.getById(id);
    }

    @PostMapping
    public boolean add(@RequestBody SysUser user) {
        return userService.save(user);
    }

    @PutMapping
    public boolean update(@RequestBody SysUser user) {
        return userService.updateById(user);
    }

    @DeleteMapping("/{id}")
    public boolean delete(@PathVariable Long id) {
        return userService.removeById(id);
    }
}
