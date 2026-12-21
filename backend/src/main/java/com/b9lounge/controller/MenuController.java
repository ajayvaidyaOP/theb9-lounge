package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1/menu")
public class MenuController {

    private final MenuCategoryRepository categoryRepository;
    private final MenuItemRepository itemRepository;
    private final MenuVariantRepository variantRepository;
    private final MenuAddonRepository addonRepository;
    private final MenuItemAddonRepository itemAddonRepository;
    private final TaxCategoryRepository taxCategoryRepository;
    private final RecipeRepository recipeRepository;
    private final RecipeIngredientRepository ingredientRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final NotificationService notificationService;

    public MenuController(MenuCategoryRepository categoryRepository, MenuItemRepository itemRepository,
                          MenuVariantRepository variantRepository, MenuAddonRepository addonRepository,
                          MenuItemAddonRepository itemAddonRepository, TaxCategoryRepository taxCategoryRepository,
                          RecipeRepository recipeRepository, RecipeIngredientRepository ingredientRepository,
                          InventoryItemRepository inventoryItemRepository, NotificationService notificationService) {
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.variantRepository = variantRepository;
        this.addonRepository = addonRepository;
        this.itemAddonRepository = itemAddonRepository;
        this.taxCategoryRepository = taxCategoryRepository;
        this.recipeRepository = recipeRepository;
        this.ingredientRepository = ingredientRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.notificationService = notificationService;
    }

    // =====================================================================
    // Categories
    // =====================================================================
    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('PERM_MENU_VIEW') or hasAuthority('PERM_ORDER_CREATE') or hasAuthority('PERM_ORDER_VIEW')")
    public ApiResponse<List<MenuCategory>> listCategories(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return ApiResponse.ok(activeOnly ? categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc()
                : categoryRepository.findAllByOrderByDisplayOrderAsc());
    }

    public record CategoryBody(@NotBlank String name, String slug, String description, String categoryType,
                               Integer displayOrder, Boolean isActive, Boolean isAlcoholic, String station) {
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<MenuCategory> createCategory(@Valid @RequestBody CategoryBody body) {
        String slug = body.slug() != null && !body.slug().isBlank() ? body.slug().trim().toLowerCase()
                : body.name().trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (categoryRepository.existsBySlug(slug)) {
            throw ApiException.conflict("SLUG_EXISTS", "A category with this slug already exists");
        }
        MenuCategory c = new MenuCategory();
        c.setName(body.name().trim());
        c.setSlug(slug);
        c.setDescription(body.description());
        c.setCategoryType(body.categoryType() != null ? body.categoryType().toUpperCase() : "FOOD");
        c.setDisplayOrder(body.displayOrder() != null ? body.displayOrder() : 0);
        c.setIsActive(body.isActive() == null || body.isActive());
        c.setIsAlcoholic(Boolean.TRUE.equals(body.isAlcoholic()));
        c.setStation(body.station() != null ? body.station().toUpperCase() : "KITCHEN");
        return ApiResponse.ok("Category created", categoryRepository.save(c));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<MenuCategory> updateCategory(@PathVariable Long id, @RequestBody CategoryBody body) {
        MenuCategory c = categoryRepository.findById(id).orElseThrow(() -> ApiException.notFound("CATEGORY_NOT_FOUND", "Category not found"));
        if (body.name() != null && !body.name().isBlank()) c.setName(body.name().trim());
        if (body.description() != null) c.setDescription(body.description());
        if (body.categoryType() != null) c.setCategoryType(body.categoryType().toUpperCase());
        if (body.displayOrder() != null) c.setDisplayOrder(body.displayOrder());
        if (body.isActive() != null) c.setIsActive(body.isActive());
        if (body.isAlcoholic() != null) c.setIsAlcoholic(body.isAlcoholic());
        if (body.station() != null) c.setStation(body.station().toUpperCase());
        return ApiResponse.ok("Category updated", categoryRepository.save(c));
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<Void> deactivateCategory(@PathVariable Long id) {
        MenuCategory c = categoryRepository.findById(id).orElseThrow(() -> ApiException.notFound("CATEGORY_NOT_FOUND", "Category not found"));
        c.setIsActive(false);
        categoryRepository.save(c);
        return ApiResponse.ok("Category deactivated", null);
    }

    // =====================================================================
    // Items
    // =====================================================================
    @GetMapping("/items")
    @PreAuthorize("hasAuthority('PERM_MENU_VIEW') or hasAuthority('PERM_ORDER_CREATE') or hasAuthority('PERM_ORDER_VIEW')")
    public ApiResponse<Map<String, Object>> listItems(@RequestParam(required = false) Long categoryId,
                                                      @RequestParam(required = false) String q,
                                                      @RequestParam(defaultValue = "false") boolean activeOnly) {
        List<MenuItem> items;
        if (categoryId != null) {
            items = activeOnly ? itemRepository.findByCategoryIdAndIsAvailableTrueOrderBySortOrderAsc(categoryId)
                    : itemRepository.findByCategoryIdOrderBySortOrderAscNameAsc(categoryId);
        } else {
            items = q != null && !q.isBlank() ? itemRepository.searchAvailable(q.trim()) : itemRepository.findAll();
        }
        Map<Long, List<MenuVariant>> variants = new HashMap<>();
        Map<Long, List<Long>> addonLinks = new HashMap<>();
        Map<Long, MenuAddon> addons = new HashMap<>();
        for (MenuAddon a : addonRepository.findAll()) addons.put(a.getId(), a);
        for (MenuVariant v : variantRepository.findAll()) {
            variants.computeIfAbsent(v.getMenuItemId(), k -> new ArrayList<>()).add(v);
        }
        for (MenuItemAddon l : itemAddonRepository.findAll()) {
            addonLinks.computeIfAbsent(l.getMenuItemId(), k -> new ArrayList<>()).add(l.getAddonId());
        }
        Map<Long, String> taxNames = new HashMap<>();
        for (TaxCategory tc : taxCategoryRepository.findAll()) taxNames.put(tc.getId(), tc.getName());

        List<Map<String, Object>> views = items.stream().map(i -> {
            Map<String, Object> m = itemView(i);
            m.put("variants", variants.getOrDefault(i.getId(), List.of()));
            m.put("addons", addonLinks.getOrDefault(i.getId(), List.of()).stream().map(addons::get).filter(Objects::nonNull)
                    .map(a -> Map.of("id", a.getId(), "name", a.getName(), "price", a.getPrice())).toList());
            m.put("taxCategoryName", i.getTaxCategoryId() != null ? taxNames.get(i.getTaxCategoryId()) : null);
            return m;
        }).toList();
        return ApiResponse.ok(Map.of("items", views, "total", views.size()));
    }

    public record VariantBody(@NotBlank String name, @NotNull @DecimalMin("0.00") BigDecimal price, Boolean isDefault, Boolean isActive) {
    }

    public record ItemBody(@NotNull Long categoryId, @NotBlank String name, String description, String imageUrl,
                           @NotNull @DecimalMin("0.00") BigDecimal price, Long taxCategoryId, String foodType,
                           String prepStation, @Min(1) @Max(240) Integer prepTimeMinutes, Boolean isAvailable,
                           Boolean isAlcoholic, @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal alcoholPercent,
                           Integer minAgeRequired, String allergens, Boolean isRecommended, Boolean isBestseller,
                           Integer sortOrder, List<VariantBody> variants, List<Long> addonIds) {
    }

    @PostMapping("/items")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<Map<String, Object>> createItem(@Valid @RequestBody ItemBody body) {
        categoryRepository.findById(body.categoryId()).orElseThrow(() -> ApiException.notFound("CATEGORY_NOT_FOUND", "Category not found"));
        if (itemRepository.existsByNameIgnoreCaseAndCategoryId(body.name().trim(), body.categoryId())) {
            throw ApiException.conflict("ITEM_EXISTS", "An item with this name already exists in the category");
        }
        MenuItem item = new MenuItem();
        applyItem(item, body);
        item = itemRepository.save(item);
        saveVariants(item.getId(), body.variants());
        saveAddonLinks(item.getId(), body.addonIds());
        return ApiResponse.ok("Menu item created", itemView(item));
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<Map<String, Object>> updateItem(@PathVariable Long id, @RequestBody ItemBody body) {
        MenuItem item = itemRepository.findById(id).orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        applyItem(item, body);
        item = itemRepository.save(item);
        if (body.variants() != null) {
            for (MenuVariant v : variantRepository.findByMenuItemId(id)) {
                v.setIsActive(false);
                variantRepository.save(v);
            }
            saveVariants(id, body.variants());
        }
        if (body.addonIds() != null) {
            saveAddonLinks(id, body.addonIds());
        }
        return ApiResponse.ok("Menu item updated", itemView(item));
    }

    @DeleteMapping("/items/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<Void> deactivateItem(@PathVariable Long id) {
        MenuItem item = itemRepository.findById(id).orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        item.setIsAvailable(false);
        itemRepository.save(item);
        notificationService.broadcast("/topic/kitchen", Map.of("event", "MENU_CHANGED"));
        return ApiResponse.ok("Menu item marked unavailable", null);
    }

    @PatchMapping("/items/{id}/availability")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE') or hasAuthority('PERM_KITCHEN_MANAGE') or hasAuthority('PERM_BAR_MANAGE')")
    public ApiResponse<Map<String, Object>> toggleAvailability(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        MenuItem item = itemRepository.findById(id).orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        item.setIsAvailable(Boolean.TRUE.equals(body.get("isAvailable")));
        itemRepository.save(item);
        return ApiResponse.ok("Availability updated", itemView(item));
    }

    private void applyItem(MenuItem item, ItemBody body) {
        if (body.categoryId() != null) item.setCategoryId(body.categoryId());
        if (body.name() != null && !body.name().isBlank()) item.setName(body.name().trim());
        if (body.description() != null) item.setDescription(body.description());
        if (body.imageUrl() != null) item.setImageUrl(body.imageUrl());
        if (body.price() != null) item.setPrice(body.price());
        if (body.taxCategoryId() != null) item.setTaxCategoryId(body.taxCategoryId());
        if (body.foodType() != null) item.setFoodType(body.foodType().toUpperCase());
        if (body.prepStation() != null) item.setPrepStation(body.prepStation().toUpperCase());
        if (body.prepTimeMinutes() != null) item.setPrepTimeMinutes(body.prepTimeMinutes());
        if (body.isAvailable() != null) item.setIsAvailable(body.isAvailable());
        if (body.isAlcoholic() != null) item.setIsAlcoholic(body.isAlcoholic());
        if (body.alcoholPercent() != null) item.setAlcoholPercent(body.alcoholPercent());
        if (body.minAgeRequired() != null) item.setMinAgeRequired(body.minAgeRequired());
        if (body.allergens() != null) item.setAllergens(body.allergens());
        if (body.isRecommended() != null) item.setIsRecommended(body.isRecommended());
        if (body.isBestseller() != null) item.setIsBestseller(body.isBestseller());
        if (body.sortOrder() != null) item.setSortOrder(body.sortOrder());
        if (item.getFoodType() == null) item.setFoodType("VEG");
        if (item.getPrepStation() == null) item.setPrepStation("KITCHEN");
        if (item.getPrepTimeMinutes() == null) item.setPrepTimeMinutes(15);
        if (item.getIsAvailable() == null) item.setIsAvailable(true);
        if (item.getIsAlcoholic() == null) item.setIsAlcoholic(false);
        if (item.getMinAgeRequired() == null) item.setMinAgeRequired(0);
        if (item.getIsRecommended() == null) item.setIsRecommended(false);
        if (item.getIsBestseller() == null) item.setIsBestseller(false);
        if (item.getSortOrder() == null) item.setSortOrder(0);
    }

    private void saveVariants(Long itemId, List<VariantBody> variants) {
        if (variants == null) return;
        for (VariantBody vb : variants) {
            MenuVariant v = new MenuVariant();
            v.setMenuItemId(itemId);
            v.setName(vb.name().trim());
            v.setPrice(vb.price());
            v.setIsDefault(Boolean.TRUE.equals(vb.isDefault()));
            v.setIsActive(vb.isActive() == null || vb.isActive());
            variantRepository.save(v);
        }
    }

    private void saveAddonLinks(Long itemId, List<Long> addonIds) {
        if (addonIds == null) return;
        itemAddonRepository.deleteByMenuItemId(itemId);
        for (Long addonId : addonIds) {
            if (addonRepository.existsById(addonId)) {
                MenuItemAddon link = new MenuItemAddon();
                link.setMenuItemId(itemId);
                link.setAddonId(addonId);
                itemAddonRepository.save(link);
            }
        }
    }

    // =====================================================================
    // Add-ons
    // =====================================================================
    @GetMapping("/addons")
    @PreAuthorize("hasAuthority('PERM_MENU_VIEW') or hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<List<MenuAddon>> listAddons() {
        return ApiResponse.ok(addonRepository.findAll());
    }

    public record AddonBody(@NotBlank String name, @NotNull @DecimalMin("0.00") BigDecimal price, Boolean isActive) {
    }

    @PostMapping("/addons")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<MenuAddon> createAddon(@Valid @RequestBody AddonBody body) {
        MenuAddon a = new MenuAddon();
        a.setName(body.name().trim());
        a.setPrice(body.price());
        a.setIsActive(body.isActive() == null || body.isActive());
        return ApiResponse.ok("Add-on created", addonRepository.save(a));
    }

    @PutMapping("/addons/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE')")
    public ApiResponse<MenuAddon> updateAddon(@PathVariable Long id, @RequestBody AddonBody body) {
        MenuAddon a = addonRepository.findById(id).orElseThrow(() -> ApiException.notFound("ADDON_NOT_FOUND", "Add-on not found"));
        if (body.name() != null && !body.name().isBlank()) a.setName(body.name().trim());
        if (body.price() != null) a.setPrice(body.price());
        if (body.isActive() != null) a.setIsActive(body.isActive());
        return ApiResponse.ok("Add-on updated", addonRepository.save(a));
    }

    // =====================================================================
    // Recipes
    // =====================================================================
    @GetMapping("/items/{itemId}/recipes")
    @PreAuthorize("hasAuthority('PERM_MENU_VIEW') or hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<List<Map<String, Object>>> getRecipes(@PathVariable Long itemId) {
        List<Recipe> recipes = recipeRepository.findByMenuItemId(itemId);
        return ApiResponse.ok(recipes.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("menuItemId", r.getMenuItemId());
            m.put("menuVariantId", r.getMenuVariantId());
            m.put("name", r.getName());
            m.put("yieldQuantity", r.getYieldQuantity());
            m.put("isActive", r.getIsActive());
            m.put("notes", r.getNotes());
            m.put("ingredients", ingredientRepository.findByRecipeId(r.getId()).stream().map(ri -> {
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("id", ri.getId());
                im.put("inventoryItemId", ri.getInventoryItemId());
                im.put("inventoryItemName", inventoryItemRepository.findById(ri.getInventoryItemId()).map(InventoryItem::getName).orElse(null));
                im.put("quantity", ri.getQuantity());
                im.put("unit", ri.getUnit());
                im.put("isOptional", ri.getIsOptional());
                return im;
            }).toList());
            return m;
        }).toList());
    }

    public record RecipeIngredientBody(@NotNull Long inventoryItemId, @NotNull @DecimalMin("0.0001") BigDecimal quantity,
                                       String unit, Boolean isOptional) {
    }

    public record RecipeBody(Long menuVariantId, String name, @DecimalMin("0.01") BigDecimal yieldQuantity,
                             Boolean isActive, String notes, @NotEmpty List<RecipeIngredientBody> ingredients) {
    }

    @PostMapping("/items/{itemId}/recipes")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE') or hasAuthority('PERM_INVENTORY_MANAGE')")
    public ApiResponse<Recipe> saveRecipe(@PathVariable Long itemId, @Valid @RequestBody RecipeBody body) {
        itemRepository.findById(itemId).orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        Recipe r = new Recipe();
        r.setMenuItemId(itemId);
        r.setMenuVariantId(body.menuVariantId());
        r.setName(body.name() != null ? body.name() : "Recipe");
        r.setYieldQuantity(body.yieldQuantity() != null ? body.yieldQuantity() : BigDecimal.ONE);
        r.setIsActive(body.isActive() == null || body.isActive());
        r.setNotes(body.notes());
        r = recipeRepository.save(r);
        for (RecipeIngredientBody ib : body.ingredients()) {
            inventoryItemRepository.findById(ib.inventoryItemId())
                    .orElseThrow(() -> ApiException.badRequest("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found: " + ib.inventoryItemId()));
            RecipeIngredient ri = new RecipeIngredient();
            ri.setRecipeId(r.getId());
            ri.setInventoryItemId(ib.inventoryItemId());
            ri.setQuantity(ib.quantity());
            ri.setUnit(ib.unit());
            ri.setIsOptional(Boolean.TRUE.equals(ib.isOptional()));
            ingredientRepository.save(ri);
        }
        return ApiResponse.ok("Recipe saved", r);
    }

    @DeleteMapping("/recipes/{id}")
    @PreAuthorize("hasAuthority('PERM_MENU_MANAGE') or hasAuthority('PERM_INVENTORY_MANAGE')")
    public ApiResponse<Void> deleteRecipe(@PathVariable Long id) {
        Recipe r = recipeRepository.findById(id).orElseThrow(() -> ApiException.notFound("RECIPE_NOT_FOUND", "Recipe not found"));
        ingredientRepository.deleteByRecipeId(id);
        recipeRepository.delete(r);
        return ApiResponse.ok("Recipe removed", null);
    }

    private Map<String, Object> itemView(MenuItem i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("categoryId", i.getCategoryId());
        m.put("name", i.getName());
        m.put("description", i.getDescription());
        m.put("imageUrl", i.getImageUrl());
        m.put("price", i.getPrice());
        m.put("taxCategoryId", i.getTaxCategoryId());
        m.put("foodType", i.getFoodType());
        m.put("prepStation", i.getPrepStation());
        m.put("prepTimeMinutes", i.getPrepTimeMinutes());
        m.put("isAvailable", i.getIsAvailable());
        m.put("isAlcoholic", i.getIsAlcoholic());
        m.put("alcoholPercent", i.getAlcoholPercent());
        m.put("minAgeRequired", i.getMinAgeRequired());
        m.put("allergens", i.getAllergens());
        m.put("isRecommended", i.getIsRecommended());
        m.put("isBestseller", i.getIsBestseller());
        m.put("isDemo", i.getIsDemo());
        m.put("sortOrder", i.getSortOrder());
        return m;
    }
}
