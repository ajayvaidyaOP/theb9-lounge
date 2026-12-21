package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class StaffController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final StaffShiftRepository shiftRepository;
    private final StaffShiftAssignmentRepository assignmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public StaffController(UserRepository userRepository, RoleRepository roleRepository,
                           PermissionRepository permissionRepository, StaffProfileRepository staffProfileRepository,
                           StaffShiftRepository shiftRepository, StaffShiftAssignmentRepository assignmentRepository,
                           AttendanceRepository attendanceRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.shiftRepository = shiftRepository;
        this.assignmentRepository = assignmentRepository;
        this.attendanceRepository = attendanceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    // =====================================================================
    // USERS (ADMIN)
    // =====================================================================
    @GetMapping("/users")
    @PreAuthorize("hasAuthority('PERM_USER_VIEW') or hasAuthority('PERM_STAFF_VIEW')")
    public ApiResponse<List<Map<String, Object>>> listUsers() {
        Map<Long, String> roleNames = new HashMap<>();
        for (Role r : roleRepository.findAll()) roleNames.put(r.getId(), r.getName());
        return ApiResponse.ok(userRepository.findAll().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("email", u.getEmail());
            m.put("fullName", u.getFullName());
            m.put("phone", u.getPhone());
            m.put("roleId", u.getRoleId());
            m.put("roleName", roleNames.get(u.getRoleId()));
            m.put("isActive", u.getIsActive());
            m.put("isAccountLocked", u.getIsAccountLocked());
            m.put("lastLoginAt", u.getLastLoginAt() != null ? u.getLastLoginAt().toString() : null);
            m.put("createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toString() : null);
            return m;
        }).sorted(Comparator.comparing(m -> String.valueOf(m.get("username")))).toList());
    }

    public record UserBody(@NotBlank @Pattern(regexp = "[A-Za-z0-9_.]{3,40}", message = "3–40 letters, digits, dot or underscore") String username,
                           @NotBlank @Email String email, @NotBlank String fullName, String phone,
                           @NotNull Long roleId, @Size(min = 8, max = 100) String password, Boolean isActive,
                           String designation, String department, BigDecimal monthlySalary) {
    }

    @PostMapping("/users")
    @PreAuthorize("hasAuthority('PERM_USER_MANAGE')")
    public ApiResponse<Map<String, Object>> createUser(@Valid @RequestBody UserBody body) {
        if (userRepository.existsByUsernameIgnoreCase(body.username().trim())) {
            throw ApiException.conflict("USERNAME_EXISTS", "This username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(body.email().trim())) {
            throw ApiException.conflict("EMAIL_EXISTS", "This email is already registered");
        }
        roleRepository.findById(body.roleId()).orElseThrow(() -> ApiException.notFound("ROLE_NOT_FOUND", "Role not found"));
        if (body.password() == null || body.password().length() < 8) {
            throw ApiException.badRequest("PASSWORD_REQUIRED", "A password of at least 8 characters is required for a new user");
        }
        User u = new User();
        u.setUsername(body.username().trim());
        u.setEmail(body.email().trim().toLowerCase());
        u.setFullName(body.fullName().trim());
        u.setPhone(body.phone());
        u.setRoleId(body.roleId());
        u.setPasswordHash(passwordEncoder.encode(body.password()));
        u.setIsActive(body.isActive() == null || body.isActive());
        u.setIsAccountLocked(false);
        u.setFailedLoginAttempts(0);
        u.setMustChangePassword(false);
        u = userRepository.save(u);

        StaffProfile profile = new StaffProfile();
        profile.setUserId(u.getId());
        profile.setEmployeeCode("B9-" + String.format("%04d", u.getId()));
        profile.setDesignation(body.designation());
        profile.setDepartment(body.department());
        profile.setMonthlySalary(body.monthlySalary());
        profile.setDateOfJoining(LocalDate.now());
        profile.setIsOnDuty(false);
        staffProfileRepository.save(profile);
        auditService.logNow("USER_CREATED", "USER", String.valueOf(u.getId()), "Created user " + u.getUsername());
        return ApiResponse.ok("User created", Map.of("id", u.getId(), "username", u.getUsername()));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasAuthority('PERM_USER_MANAGE')")
    public ApiResponse<Map<String, Object>> updateUser(@PathVariable Long id, @RequestBody UserBody body) {
        User u = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (body.email() != null && !body.email().isBlank() && !body.email().trim().equalsIgnoreCase(u.getEmail())) {
            if (userRepository.existsByEmailIgnoreCase(body.email().trim())) {
                throw ApiException.conflict("EMAIL_EXISTS", "This email is already registered");
            }
            u.setEmail(body.email().trim().toLowerCase());
        }
        if (body.fullName() != null && !body.fullName().isBlank()) u.setFullName(body.fullName().trim());
        if (body.phone() != null) u.setPhone(body.phone());
        if (body.roleId() != null) {
            roleRepository.findById(body.roleId()).orElseThrow(() -> ApiException.notFound("ROLE_NOT_FOUND", "Role not found"));
            u.setRoleId(body.roleId());
        }
        if (body.isActive() != null) u.setIsActive(body.isActive());
        userRepository.save(u);
        return ApiResponse.ok("User updated", Map.of("id", u.getId()));
    }

    @PostMapping("/users/{id}/reset-password")
    @PreAuthorize("hasAuthority('PERM_USER_MANAGE')")
    public ApiResponse<Void> adminResetPassword(@PathVariable Long id, @RequestBody Map<String, String> body) {
        User u = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        String newPassword = body.get("newPassword");
        if (newPassword == null || newPassword.length() < 8) {
            throw ApiException.badRequest("PASSWORD_TOO_SHORT", "Password must be at least 8 characters");
        }
        u.setPasswordHash(passwordEncoder.encode(newPassword));
        u.setMustChangePassword(true);
        u.setIsAccountLocked(false);
        u.setFailedLoginAttempts(0);
        userRepository.save(u);
        auditService.logNow("PASSWORD_RESET_BY_ADMIN", "USER", String.valueOf(id), "Admin reset password for " + u.getUsername());
        return ApiResponse.ok("Password reset. User will be prompted to change it at next login.", null);
    }

    @PostMapping("/users/{id}/unlock")
    @PreAuthorize("hasAuthority('PERM_USER_MANAGE')")
    public ApiResponse<Void> unlockUser(@PathVariable Long id) {
        User u = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        u.setIsAccountLocked(false);
        u.setFailedLoginAttempts(0);
        userRepository.save(u);
        return ApiResponse.ok("User unlocked", null);
    }

    // =====================================================================
    // ROLES & PERMISSIONS
    // =====================================================================
    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('PERM_ROLE_MANAGE') or hasAuthority('PERM_USER_MANAGE')")
    public ApiResponse<List<Map<String, Object>>> listRoles() {
        return ApiResponse.ok(roleRepository.findAll().stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("code", r.getCode());
            m.put("name", r.getName());
            m.put("description", r.getDescription());
            m.put("isSystem", r.getIsSystem());
            m.put("permissions", r.getPermissions().stream().map(Permission::getCode).sorted().toList());
            return m;
        }).toList());
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('PERM_ROLE_MANAGE')")
    public ApiResponse<List<Permission>> listPermissions() {
        return ApiResponse.ok(permissionRepository.findAll());
    }

    public record RolePermissionsBody(@NotEmpty List<String> permissionCodes) {
    }

    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('PERM_ROLE_MANAGE')")
    public ApiResponse<Map<String, Object>> updateRolePermissions(@PathVariable Long id, @RequestBody RolePermissionsBody body) {
        Role role = roleRepository.findById(id).orElseThrow(() -> ApiException.notFound("ROLE_NOT_FOUND", "Role not found"));
        if (Boolean.TRUE.equals(role.getIsSystem()) && "SUPER_ADMIN".equals(role.getCode())) {
            throw ApiException.badRequest("SYSTEM_ROLE_LOCKED", "SUPER_ADMIN permissions cannot be modified");
        }
        Set<Permission> perms = new HashSet<>(permissionRepository.findByCodeIn(body.permissionCodes()));
        role.setPermissions(perms);
        roleRepository.save(role);
        auditService.logNow("ROLE_PERMISSIONS_UPDATED", "ROLE", String.valueOf(id), "Permissions for " + role.getCode() + " updated");
        return ApiResponse.ok("Role permissions updated", Map.of("role", role.getCode(), "count", perms.size()));
    }

    // =====================================================================
    // STAFF PROFILES
    // =====================================================================
    @GetMapping("/staff")
    @PreAuthorize("hasAuthority('PERM_STAFF_VIEW')")
    public ApiResponse<List<Map<String, Object>>> listStaff() {
        Map<Long, User> users = new HashMap<>();
        for (User u : userRepository.findAll()) users.put(u.getId(), u);
        return ApiResponse.ok(staffProfileRepository.findAll().stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("userId", p.getUserId());
            User u = users.get(p.getUserId());
            m.put("fullName", u != null ? u.getFullName() : null);
            m.put("username", u != null ? u.getUsername() : null);
            m.put("email", u != null ? u.getEmail() : null);
            m.put("roleId", u != null ? u.getRoleId() : null);
            m.put("isActive", u != null ? u.getIsActive() : null);
            m.put("employeeCode", p.getEmployeeCode());
            m.put("designation", p.getDesignation());
            m.put("department", p.getDepartment());
            m.put("dateOfJoining", p.getDateOfJoining() != null ? p.getDateOfJoining().toString() : null);
            m.put("monthlySalary", p.getMonthlySalary());
            m.put("isOnDuty", p.getIsOnDuty());
            return m;
        }).toList());
    }

    public record StaffProfileBody(String designation, String department, String dateOfJoining, BigDecimal monthlySalary,
                                   String address, String emergencyContact, String bankAccount, Boolean isOnDuty, String notes) {
    }

    @PutMapping("/staff/{userId}/profile")
    @PreAuthorize("hasAuthority('PERM_STAFF_MANAGE')")
    public ApiResponse<StaffProfile> updateStaffProfile(@PathVariable Long userId, @RequestBody StaffProfileBody body) {
        userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        StaffProfile p = staffProfileRepository.findByUserId(userId).orElseGet(() -> {
            StaffProfile np = new StaffProfile();
            np.setUserId(userId);
            np.setEmployeeCode("B9-" + String.format("%04d", userId));
            return np;
        });
        if (body.designation() != null) p.setDesignation(body.designation());
        if (body.department() != null) p.setDepartment(body.department());
        if (body.dateOfJoining() != null && !body.dateOfJoining().isBlank()) p.setDateOfJoining(LocalDate.parse(body.dateOfJoining()));
        if (body.monthlySalary() != null) p.setMonthlySalary(body.monthlySalary());
        if (body.address() != null) p.setAddress(body.address());
        if (body.emergencyContact() != null) p.setEmergencyContact(body.emergencyContact());
        if (body.bankAccount() != null) p.setBankAccount(body.bankAccount());
        if (body.isOnDuty() != null) p.setIsOnDuty(body.isOnDuty());
        if (body.notes() != null) p.setNotes(body.notes());
        return ApiResponse.ok("Staff profile updated", staffProfileRepository.save(p));
    }

    // =====================================================================
    // SHIFTS & ATTENDANCE
    // =====================================================================
    @GetMapping("/shifts")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE') or hasAuthority('PERM_STAFF_VIEW')")
    public ApiResponse<List<Map<String, Object>>> listShifts(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        LocalDate start = from != null && !from.isBlank() ? LocalDate.parse(from) : LocalDate.now().minusDays(3);
        LocalDate end = to != null && !to.isBlank() ? LocalDate.parse(to) : LocalDate.now().plusDays(10);
        List<StaffShift> shifts = shiftRepository.findByShiftDateBetweenOrderByStartTimeAsc(start, end);
        Map<Long, User> users = new HashMap<>();
        for (User u : userRepository.findAll()) users.put(u.getId(), u);
        return ApiResponse.ok(shifts.stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("shiftDate", s.getShiftDate().toString());
            m.put("shiftName", s.getShiftName());
            m.put("startTime", s.getStartTime() != null ? s.getStartTime().toString() : null);
            m.put("endTime", s.getEndTime() != null ? s.getEndTime().toString() : null);
            m.put("status", s.getStatus());
            m.put("notes", s.getNotes());
            m.put("assignments", assignmentRepository.findByShiftId(s.getId()).stream().map(a -> Map.of(
                    "id", a.getId(), "userId", a.getUserId(),
                    "staffName", users.get(a.getUserId()) != null ? users.get(a.getUserId()).getFullName() : "—",
                    "assignedRole", a.getAssignedRole() == null ? "" : a.getAssignedRole(),
                    "isCheckedIn", Boolean.TRUE.equals(a.getIsCheckedIn()))).toList());
            return m;
        }).toList());
    }

    public record ShiftBody(@NotNull LocalDate shiftDate, @NotBlank String shiftName, @NotNull LocalTime startTime,
                            @NotNull LocalTime endTime, String notes, List<Long> userIds) {
    }

    @PostMapping("/shifts")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE')")
    public ApiResponse<Map<String, Object>> createShift(@Valid @RequestBody ShiftBody body) {
        if (!body.endTime().isAfter(body.startTime())) {
            throw ApiException.badRequest("INVALID_TIME", "Shift end time must be after start time");
        }
        StaffShift s = new StaffShift();
        s.setShiftDate(body.shiftDate());
        s.setShiftName(body.shiftName());
        s.setStartTime(body.shiftDate().atTime(body.startTime()));
        s.setEndTime(body.shiftDate().atTime(body.endTime()));
        s.setStatus("SCHEDULED");
        s.setNotes(body.notes());
        s.setCreatedBy(CurrentUser.id());
        s = shiftRepository.save(s);
        if (body.userIds() != null) {
            for (Long uid : body.userIds()) {
                if (!userRepository.existsById(uid)) continue;
                StaffShiftAssignment a = new StaffShiftAssignment();
                a.setShiftId(s.getId());
                a.setUserId(uid);
                a.setIsCheckedIn(false);
                assignmentRepository.save(a);
            }
        }
        return ApiResponse.ok("Shift created", Map.of("id", s.getId()));
    }

    public record AssignBody(@NotNull Long shiftId, @NotNull Long userId, String assignedRole, Long sectionId) {
    }

    @PostMapping("/shifts/assign")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE')")
    public ApiResponse<StaffShiftAssignment> assignToShift(@Valid @RequestBody AssignBody body) {
        shiftRepository.findById(body.shiftId()).orElseThrow(() -> ApiException.notFound("SHIFT_NOT_FOUND", "Shift not found"));
        userRepository.findById(body.userId()).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (assignmentRepository.findByShiftIdAndUserId(body.shiftId(), body.userId()).isPresent()) {
            throw ApiException.conflict("ALREADY_ASSIGNED", "Staff member is already assigned to this shift");
        }
        StaffShiftAssignment a = new StaffShiftAssignment();
        a.setShiftId(body.shiftId());
        a.setUserId(body.userId());
        a.setAssignedRole(body.assignedRole());
        a.setSectionId(body.sectionId());
        a.setIsCheckedIn(false);
        return ApiResponse.ok("Staff assigned to shift", assignmentRepository.save(a));
    }

    @PostMapping("/shifts/{id}/check-in")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE')")
    public ApiResponse<Attendance> shiftCheckIn(@PathVariable Long id, @RequestParam Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        StaffShift shift = shiftRepository.findById(id).orElseThrow(() -> ApiException.notFound("SHIFT_NOT_FOUND", "Shift not found"));
        Attendance att = attendanceRepository.findByUserIdAndWorkDate(userId, shift.getShiftDate()).orElseGet(() -> {
            Attendance a = new Attendance();
            a.setUserId(userId);
            a.setWorkDate(shift.getShiftDate());
            return a;
        });
        if (att.getCheckInAt() != null) {
            throw ApiException.conflict("ALREADY_CHECKED_IN", user.getFullName() + " is already checked in for this date");
        }
        att.setCheckInAt(LocalDateTime.now());
        att.setStatus("PRESENT");
        att = attendanceRepository.save(att);
        assignmentRepository.findByShiftIdAndUserId(id, userId).ifPresent(a -> {
            a.setIsCheckedIn(true);
            a.setCheckedInAt(LocalDateTime.now());
            assignmentRepository.save(a);
        });
        return ApiResponse.ok("Checked in", att);
    }

    @PostMapping("/shifts/{id}/check-out")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE')")
    public ApiResponse<Attendance> shiftCheckOut(@PathVariable Long id, @RequestParam Long userId) {
        StaffShift shift = shiftRepository.findById(id).orElseThrow(() -> ApiException.notFound("SHIFT_NOT_FOUND", "Shift not found"));
        Attendance att = attendanceRepository.findByUserIdAndWorkDate(userId, shift.getShiftDate())
                .orElseThrow(() -> ApiException.badRequest("NOT_CHECKED_IN", "No check-in found for this staff member on this date"));
        if (att.getCheckOutAt() != null) {
            throw ApiException.conflict("ALREADY_CHECKED_OUT", "Already checked out");
        }
        att.setCheckOutAt(LocalDateTime.now());
        if (att.getCheckInAt() != null) {
            long minutes = java.time.Duration.between(att.getCheckInAt(), att.getCheckOutAt()).toMinutes();
            att.setWorkedMinutes((int) Math.max(0, minutes));
        }
        att = attendanceRepository.save(att);
        assignmentRepository.findByShiftIdAndUserId(id, userId).ifPresent(a -> {
            a.setCheckedOutAt(LocalDateTime.now());
            assignmentRepository.save(a);
        });
        return ApiResponse.ok("Checked out", att);
    }

    @GetMapping("/attendance")
    @PreAuthorize("hasAuthority('PERM_SHIFT_MANAGE') or hasAuthority('PERM_STAFF_VIEW')")
    public ApiResponse<List<Attendance>> attendance(@RequestParam(required = false) String date) {
        LocalDate d = date != null && !date.isBlank() ? LocalDate.parse(date) : LocalDate.now();
        return ApiResponse.ok(attendanceRepository.findByWorkDate(d));
    }
}
