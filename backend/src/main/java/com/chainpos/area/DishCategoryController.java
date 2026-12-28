package com.chainpos.area;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dish-categories")
public class DishCategoryController {
    private final StoreAreaService service;

    public DishCategoryController(StoreAreaService service) {
        this.service = service;
    }

    @GetMapping("/tree")
    @RequirePerm("basic:area:list")
    public Result<List<Map<String, Object>>> tree() {
        return Result.ok(service.categoryTree());
    }
}
