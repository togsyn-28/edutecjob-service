package com.togsyn.tech.controller;

import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    private static final Logger logger=LoggerFactory.getLogger(UserController.class);

    @Autowired
    private UserDetailsRepository userDetailsRepository;

    @Autowired
    private UserService userService;

    // ================= LOGIN =================
   /* @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody UserDetails loginRequest) {
        try {
            UserDetails user = userDetailsRepository.findByEmail(loginRequest.getEmail());

            if (user == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "User not found"));
            }

            if (!user.getPassword().equals(loginRequest.getPassword())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid credentials"));
            }

            return ResponseEntity.ok(user);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }*/

    // ================= SIGNUP =================
    /*@PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody UserDetails newUser) {
        UserDetails existingUser = userDetailsRepository.findByEmail(newUser.getEmail());

        if (existingUser != null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Email already exists"));
        }

        return ResponseEntity.ok(userDetailsRepository.save(newUser));
    }*/

    // ================= MORE INFO =================
    @PostMapping("/more-info")
    public ResponseEntity<?> saveMoreInfo(
            @RequestBody UserDetailsDTO dto) {

//        userService.saveMoreInfo(dto);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "More Info Saved Successfully"));
    }

    // ================= GET SKILLS =================
    @GetMapping("/skills")
    public ResponseEntity<List<Skill>> getAllSkills() {
        logger.info("Fetching all skills");
        List<Skill> skills = userService.getAllSkills();
        logger.info("Fetched {} skills", skills.size());
        return ResponseEntity.ok(skills);
    }



    // ================= OPPOSITE USERS =================


    @GetMapping("/dashboard")
    public ResponseEntity<Page<UserDetailsDTO>> getOppositeUsers(
            @RequestParam String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam Map<String, String> filters) {

        Pageable pageable = PageRequest.of(page, size);
        Page<UserDetailsDTO> result = userService.getOppositeUsers(role, pageable, filters);
        return ResponseEntity.ok(result);
    }

    // ================= CREATED ON FILTERS =================
    @GetMapping("/created-on-filters")
    public ResponseEntity<List<Map<String, String>>> getCreatedOnFilters() {
        List<Map<String, String>> filters = List.of(
                Map.of("code", "TODAY", "name", "Today"),
                Map.of("code", "YESTERDAY", "name", "Yesterday"),
                Map.of("code", "LAST_7_DAYS", "name", "Past Week"),
                Map.of("code", "LAST_30_DAYS", "name", "Past Month"),
                Map.of("code", "LAST_3_MONTHS", "name", "Past 3 Months"),
                Map.of("code", "LAST_6_MONTHS", "name", "Past 6 Months"),
                Map.of("code", "LAST_1_YEAR", "name", "Past Year"),
                Map.of("code", "CUSTOM", "name", "Custom Range")
        );
        return ResponseEntity.ok(filters);
    }


    // ================= GET USER BY USERID =================
    @GetMapping("/{userId}")
    public ResponseEntity<UserDetailsDTO> getUserByUserId(
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userService.getUserByUserId(userId));
    }
   /* *//**//*@PutMapping("/{userId}/active")
    public ResponseEntity<Map<String, Object>> toggleActive(
            @PathVariable String userId,
            @RequestParam boolean active) {

        UserDetails user = userDetailsRepository.findByUserId(userId);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "User not found"));
        }

       // user.setActive(active);
        userDetailsRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "active", active,
                "message", "Active status updated successfully"
        ));
    }
*/
   @GetMapping("/{viewerUserId}/view/{targetUserId}")
   public ResponseEntity<UserDetailsDTO> viewUserProfile(
           @PathVariable String viewerUserId,
           @PathVariable String targetUserId) {

       return ResponseEntity.ok(
               userService.viewUserProfile(
                       viewerUserId,
                       targetUserId));
   }

    @GetMapping("/{viewerUserId}/views-made")
    public ResponseEntity<Map<String, Long>>
    getViewsMade(@PathVariable String viewerUserId) {
        Long viewsMade = userService.getViewsMade(viewerUserId);
        return ResponseEntity.ok(
                Map.of("viewsMade", viewsMade));
    }

    @GetMapping("/notifications/{receiverUserId}")
    public ResponseEntity<?> getNotifications(
            @PathVariable String receiverUserId) {

        return ResponseEntity.ok(
                userService.getNotifications(
                        receiverUserId
                )
        );
    }

    @PutMapping("/notifications/{notificationId}/consume")
    public ResponseEntity<?> consumeNotification(
            @PathVariable Long notificationId) {

        userService.consumeNotification(notificationId);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Notification consumed successfully"
                )
        );
    }






}

