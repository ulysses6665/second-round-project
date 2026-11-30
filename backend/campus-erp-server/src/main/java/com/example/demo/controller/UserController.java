/*
package com.example.demo.controller;

import com.example.demo.entity.User;
import org.springframework.web.bind.annotation.*;
@RequestMapping("/user")
@RestController
public class UserController {
    //新增用户
    @PostMapping
    public String createuser(@RequestBody User user) {
        return "User created successfully";
    }
//获取所有用户
    @GetMapping
    public String userAll() {
        return "All users";
    }
//根据id获取用户
    @GetMapping("/{id}")
    public String userById(@PathVariable long id) {
        return "User by id";
    }
    //修改用户
    @PutMapping("/{id}")
    public String update(@PathVariable long id, @RequestBody User user) {
        return "User updated successfully";
    }
    //删除用户
    @DeleteMapping("/{id}")
    public String delete(@PathVariable long id, @RequestBody User user) {
        return "User deleted successfully";
    }
}
*/
