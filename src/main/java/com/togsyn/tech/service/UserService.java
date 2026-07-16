package com.togsyn.tech.service;

import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.dto.UserSubskillDTO;
import com.togsyn.tech.dto.WalletDTO;
import com.togsyn.tech.dto.AddressDTO;
import com.togsyn.tech.dto.UserSkillDTO;
import com.togsyn.tech.dto.NotificationDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.NotificationNotFoundException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.KeycloakUtility;
import jakarta.persistence.criteria.Predicate;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

import java.util.ArrayList;
import java.util.List;


@Service
public class UserService {
    private static final Logger logger= LoggerFactory.getLogger(UserService.class);
    @Autowired
    private UserDetailsRepository userDetailsRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private SubSkillRepository subSkillRepository;

    @Autowired
    private KeycloakUtility keycloakUtility;

    @Autowired
    private CountryRepository countryRepository;

    @Autowired
    private StateRepository stateRepository;

    @Autowired
    private CityRepository cityRepository;

    private UserDetails User;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private ViewCountRepository viewCountRepository;

    @Autowired
    private UserNotificationRepository userNotificationRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private RoleRepository roleRepository;






   /* // ================= SAVE MORE INFO =================
    public void saveMoreInfo(UserDetailsDTO dto) {
        UserDetails user = userDetailsRepository.findByEmail(dto.getEmail());
        logger.info("Save more info request received for email:{}",dto.getEmail());
        if (user == null) {
            logger.warn("saveMoreInfo requested for non existing email:{}", dto.getEmail());
            throw new UserNotFoundException("User not found");
        }

        updateKeycloakRole(dto.getEmail(), dto.getRole());

        // ===== BASIC INFO =====
//        Role role = roleRepository .findByRoleName(dto.getRole())
//                        .orElseThrow(() -> new RuntimeException("Role not found"));
        //user.setRole(role);
        user.setGender(dto.getGender());
        user.setPhone(dto.getPhone());
        user.setExperience(dto.getExperience());
        user.setQualification(dto.getQualification());
        user.setSubject(dto.getSubject());
        user.setDescription(dto.getDescription());
        user.setMode(dto.getMode());
        user.setBudgetAmount(dto.getBudgetAmount());
        user.setBudgetType(dto.getBudgetType());
        user.setCurrency(dto.getCurrency());
        user.setProfilePhoto(dto.getProfilePhoto());

        // ===== ADDRESS =====
        if (dto.getAddress() != null) {
            AddressDTO addressDTO = dto.getAddress();
            Address address = user.getAddress();
            if (address == null) {
                address = new Address();
                address.setUserDetails(user);
            }

            address.setAddressLine1(addressDTO.getAddressLine1());
            address.setAddressLine2(addressDTO.getAddressLine2());
            address.setCountryCode(addressDTO.getCountryCode());
            address.setStateCode(addressDTO.getStateCode());
            address.setCity(addressDTO.getCity());
            address.setZipCode(addressDTO.getZipCode());

            user.setAddress(address);
        }

        // ===== SKILL =====
        if (dto.getUserSkill() != null) {
            Skill skillDTO = dto.getUserSkill().getSkill();
            Skill skill = skillRepository.findById(skillDTO.getId())
                    .orElseThrow(() -> new RuntimeException("Skill not found"));

            UserSkill userSkill = user.getUserSkill();
            if (userSkill == null) {
                userSkill = new UserSkill();
                userSkill.setUserDetails(user);
            }
            userSkill.setSkill(skill);

            user.setUserSkill(userSkill);
        }

        // ===== SUBSKILLS =====
        if (dto.getUserSubskills() != null && !dto.getUserSubskills().isEmpty()) {
            List<UserSubskill> userSubskills = new ArrayList<>();

            for (UserSubskillDTO subskillDTO : dto.getUserSubskills()) {
                SubSkill subskill = subSkillRepository.findById(subskillDTO.getSubskill().getId())
                        .orElseThrow(() -> new RuntimeException("Subskill not found"));

                UserSubskill userSubskill = new UserSubskill();
                userSubskill.setUserDetails(user);
                userSubskill.setSkill(user.getUserSkill().getSkill());
                userSubskill.setSubskill(subskill);

                userSubskills.add(userSubskill);
            }

            user.setUserSubskills(userSubskills);
        }

        UserDetails savedUser = userDetailsRepository.save(user);
        logger.info(" More info saved successfully for userId:{}", savedUser.getUserId());
        generateNotifications(savedUser);
    }*/

    public UserDetailsDTO getUserByUserId(String userId){
        logger.info("Fetching user profile for userId:{}",userId);
        UserDetails user= userDetailsRepository.findByUserId(userId);
        if(user==null){
            logger.warn("User profile not found for userId:{}", userId);
            throw new UserNotFoundException("User not found");
        }
        logger.info("User profile fetched successfully for userId:{}",userId);
        return mapToUserMoreInfoDTO(user);
    }



    private void updateKeycloakRole(String email, String roleName) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            String adminToken = keycloakUtility.getAdminToken();
            UserDetails userDetails = userDetailsRepository.findByEmail(email);
            String userId = userDetails.getUserId();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(adminToken);
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<Map> roleResponse = restTemplate.exchange(
                    "http://localhost:8084/admin/realms/togsyn/roles/" + roleName.toLowerCase(),
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );

            Map<String, Object> role = roleResponse.getBody();
            HttpEntity<List<Map<String, Object>>> entity = new HttpEntity<>(List.of(role), headers);

            restTemplate.postForEntity(
                    "http://localhost:8084/admin/realms/togsyn/users/" + userId + "/role-mappings/realm",
                    entity,
                    String.class
            );
        } catch (Exception e) {
            System.err.println("Error assigning role in Keycloak: " + e.getMessage());
        }
    }



    // ================= GET ALL SKILLS =================
    public List<Skill> getAllSkills() {
        logger.info("Fetching all skills from repository");
        List<Skill> skills = skillRepository.findAll();
        logger.info("Total skills fetched:{}", skills.size());
        return skills;
    }
    @NullMarked
    public Page<UserDetailsDTO> getOppositeUsers(String role, Pageable pageable, Map<String, String> filters) {
        String oppositeRole = role.equalsIgnoreCase("student") ? "teacher" : "student";


        Specification<UserDetails> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(cb.lower(root.get("role").get("roleName")),
                            oppositeRole.toLowerCase()
                    )
            );
            if (filters.containsKey("state")) {
                predicates.add(cb.equal(root.get("address").get("stateCode"), filters.get("state")));
            }
            if (filters.containsKey("city")) {
                predicates.add(cb.equal(root.get("address").get("city"), filters.get("city")));
            }
            if (filters.containsKey("country")) {
                predicates.add(cb.equal(root.get("address").get("countryCode"), filters.get("country")));
            }
            if (filters.containsKey("gender")) {
                predicates.add(cb.equal(root.get("gender"), filters.get("gender")));
            }
            if (filters.containsKey("budget")) {
                predicates.add(cb.lessThanOrEqualTo(root.get("budgetAmount"), Double.valueOf(filters.get("budget"))));

            }
            if (filters.containsKey("skill")) {
                predicates.add(cb.equal(root.join("userSkill").get("skill").get("id"), Long.valueOf(filters.get("skill"))));
            }
            if (filters.containsKey("subskill")) {
                predicates.add(cb.like(root.join("userSubskills").join("subskill").get("name"),
                        "%" + filters.get("subskill") + "%"));
            }
            if (filters.containsKey("active")) {
                boolean activeFilter = Boolean.parseBoolean(filters.get("active"));
                predicates.add(cb.equal(root.get("active"), activeFilter));
            }

            // ✅ Created Date filter
            if (filters.containsKey("createdOn")) {
                String createdOn = filters.get("createdOn");
                LocalDateTime now = LocalDateTime.now();

                switch (createdOn) {
                    case "TODAY":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.toLocalDate().atStartOfDay()));
                        break;
                    case "YESTERDAY":
                        predicates.add(cb.between(root.get("createdDate"),
                                now.minusDays(1).toLocalDate().atStartOfDay(),
                                now.toLocalDate().atStartOfDay()));
                        break;
                    case "LAST_7_DAYS":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.minusDays(7)));
                        break;
                    case "LAST_30_DAYS":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.minusDays(30)));
                        break;
                    case "LAST_3_MONTHS":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.minusMonths(3)));
                        break;
                    case "LAST_6_MONTHS":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.minusMonths(6)));
                        break;
                    case "LAST_1_YEAR":
                        predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), now.minusYears(1)));
                        break;
                    case "CUSTOM":
                        if (filters.containsKey("startDate") && filters.containsKey("endDate")) {
                            LocalDateTime start = LocalDate.parse(filters.get("startDate")).atStartOfDay();
                            LocalDateTime end = LocalDate.parse(filters.get("endDate")).atTime(LocalTime.MAX);
                            predicates.add(cb.between(root.get("createdDate"), start, end));
                        }
                        break;
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<UserDetails> users = userDetailsRepository.findAll(spec, pageable);

        return users.map(user -> {
            UserDetailsDTO dto = new UserDetailsDTO();
            dto.setId(user.getId());
            dto.setUserId(user.getUserId());
            dto.setEmail(user.getEmail());
//            dto.setRole(user.getRole()!= null
//                    ? user.getRole().getRoleName() :null );
            dto.setGender(user.getGender());
            dto.setPhone(user.getPhone());
            dto.setExperience(user.getExperience());
            dto.setQualification(user.getQualification());
            dto.setSubject(user.getSubject());
            dto.setDescription(user.getDescription());
            dto.setMode(user.getMode());
            dto.setBudgetAmount(user.getBudgetAmount());
            dto.setBudgetType(user.getBudgetType());
            dto.setCurrency(user.getCurrency());
            dto.setProfilePhoto(user.getProfilePhoto());
            //dto.setActive(user.isActive());
            dto.setCreatedDate(user.getCreatedDate());
            dto.setUpdatedDate(user.getUpdatedDate());
            // ===== Address DTO =====

            AddressDTO addressDTO = null;
            if (user.getAddress() != null) {
                String countryName = user.getAddress().getCountryCode();
                String stateName = user.getAddress().getStateCode();
                String cityName = user.getAddress().getCity();

                try {
                    if (user.getAddress().getCountryCode() != null) {
                        Long countryId = Long.valueOf(user.getAddress().getCountryCode());
                        countryName = countryRepository.findById(countryId)
                                .map(Country::getCountryName)
                                .orElse(user.getAddress().getCountryCode());
                    }
                } catch (NumberFormatException ignored) {}

                try {
                    if (user.getAddress().getStateCode() != null) {
                        Long stateId = Long.valueOf(user.getAddress().getStateCode());
                        stateName = stateRepository.findById(stateId)
                                .map(State::getStateName)
                                .orElse(user.getAddress().getStateCode());
                    }
                } catch (NumberFormatException ignored) {}

                try {
                    if (user.getAddress().getCity() != null) {
                        Long cityId = Long.valueOf(user.getAddress().getCity());
                        cityName = cityRepository.findById(cityId)
                                .map(City::getCityName)
                                .orElse(user.getAddress().getCity());
                    }
                } catch (NumberFormatException ignored) {}

                addressDTO = new AddressDTO();
                addressDTO.setAddressId(user.getAddress().getAddressId());
                addressDTO.setAddressLine1(user.getAddress().getAddressLine1());
                addressDTO.setAddressLine2(user.getAddress().getAddressLine2());
                addressDTO.setZipCode(user.getAddress().getZipCode());
                addressDTO.setCountryCode(countryName);
                addressDTO.setStateCode(stateName);
                addressDTO.setCity(cityName);
            }
            dto.setAddress(addressDTO);
            // ===== Skill DTO =====
            UserSkillDTO userSkillDTO = null;
          /*  if (user.getUserSkill() != null && user.getUserSkill().getSkill() != null) {
                Skill skill = user.getUserSkill().getSkill();
                Skill skillDTO = new Skill();
                skillDTO.setId(skill.getId());
                skillDTO.setSkillName(skill.getSkillName());

                userSkillDTO = new UserSkillDTO();
                userSkillDTO.setId(user.getUserSkill().getId());
                userSkillDTO.setSkill(skillDTO);
            }*/
            dto.setUserSkill(userSkillDTO);

            // ===== Subskills DTO =====
            List<UserSubskillDTO> subskillDTOs = new ArrayList<>();
           /* if (user.getUserSubskills() != null) {
                for (UserSubskill us : user.getUserSubskills()) {
                    if (us.getSubskill() != null) {
                        SubSkill subSkillDTO = new SubSkill();
                        subSkillDTO.setId(us.getSubskill().getId());
                        subSkillDTO.setName(us.getSubskill().getName());

                        Skill skillDTO = null;
                        if (us.getSkill() != null) {
                            skillDTO = new Skill();
                            skillDTO.setId(us.getSkill().getId());
                            skillDTO.setSkillName(us.getSkill().getSkillName());
                        }

                        UserSubskillDTO userSubskillDTO = new UserSubskillDTO();
                        userSubskillDTO.setId(us.getId());
                        userSubskillDTO.setSkill(skillDTO);
                        userSubskillDTO.setSubskill(subSkillDTO);

                        subskillDTOs.add(userSubskillDTO);
                    }
                }
            }*/
            dto.setUserSubskills(subskillDTOs);

            // ===== Wallet DTO =====
            WalletDTO walletDTO = null;
            if (user.getWallet() != null) {
                walletDTO = new WalletDTO();
                walletDTO.setWalletId(user.getWallet().getWalletId());
                walletDTO.setBalance(user.getWallet().getBalance());
                walletDTO.setUpdatedAt(user.getWallet().getUpdatedAt());
            }
            dto.setWallet(walletDTO);



            // ✅ Add view counts
            dto.setViewsReceived(viewCountRepository.countByViewed(user));
            dto.setViewsMade(viewCountRepository.countByViewer(user));

            return dto;
        });
    }

    public UserDetailsDTO mapToUserMoreInfoDTO(UserDetails user) {
        UserDetailsDTO dto = new UserDetailsDTO();

        // ===== Basic Info =====
        dto.setId(user.getId());
        dto.setUserId(user.getUserId());

        dto.setEmail(user.getEmail());
        /*dto.setRole(user.getRole() != null
                        ? user.getRole().getRoleName()
                        : null
        );*/
        dto.setGender(user.getGender());
        dto.setPhone(user.getPhone());
        dto.setExperience(user.getExperience());
        dto.setQualification(user.getQualification());
        dto.setSubject(user.getSubject());
        dto.setDescription(user.getDescription());
        dto.setMode(user.getMode());
        dto.setBudgetAmount(user.getBudgetAmount());
        dto.setBudgetType(user.getBudgetType());
        dto.setCurrency(user.getCurrency());
       // dto.setActive(user.isActive());
        dto.setCreatedDate(user.getCreatedDate());
        dto.setUpdatedDate(user.getUpdatedDate());
        dto.setProfilePhoto(user.getProfilePhoto());

        // ===== Address =====
        if (user.getAddress() != null) {
            String countryName = user.getAddress().getCountryCode();
            String stateName = user.getAddress().getStateCode();
            String cityName = user.getAddress().getCity();

            try {
                if (user.getAddress().getCountryCode() != null) {
                    Long countryId = Long.valueOf(user.getAddress().getCountryCode());
                    countryName = countryRepository.findById(countryId)
                            .map(Country::getCountryName)
                            .orElse(user.getAddress().getCountryCode());
                }
            } catch (NumberFormatException ignored) {}

            try {
                if (user.getAddress().getStateCode() != null) {
                    Long stateId = Long.valueOf(user.getAddress().getStateCode());
                    stateName = stateRepository.findById(stateId)
                            .map(State::getStateName)
                            .orElse(user.getAddress().getStateCode());
                }
            } catch (NumberFormatException ignored) {}

            try {
                if (user.getAddress().getCity() != null) {
                    Long cityId = Long.valueOf(user.getAddress().getCity());
                    cityName = cityRepository.findById(cityId)
                            .map(City::getCityName)
                            .orElse(user.getAddress().getCity());
                }
            } catch (NumberFormatException ignored) {}

            AddressDTO addressDTO = new AddressDTO();
            addressDTO.setAddressId(user.getAddress().getAddressId());
            addressDTO.setAddressLine1(user.getAddress().getAddressLine1());
            addressDTO.setAddressLine2(user.getAddress().getAddressLine2());
            addressDTO.setZipCode(user.getAddress().getZipCode());
            addressDTO.setCountryCode(countryName);
            addressDTO.setStateCode(stateName);
            addressDTO.setCity(cityName);

            dto.setAddress(addressDTO);
        }


        // ===== Skill =====
      /*  if (user.getUserSkill() != null && user.getUserSkill().getSkill() != null) {
            Skill skill = user.getUserSkill().getSkill();
            Skill skillDTO = new Skill ();
            skillDTO.setId(skill.getId());
            skillDTO.setSkillName(skill.getSkillName());

            UserSkillDTO userSkillDTO = new UserSkillDTO();
            userSkillDTO.setId(user.getUserSkill().getId());
            userSkillDTO.setSkill(skillDTO);

            dto.setUserSkill(userSkillDTO);
        }*/

        // ===== Subskills =====
       /* if (user.getUserSubskills() != null) {
            List<UserSubskillDTO> subskillDTOs = new ArrayList<>();
            for (UserSubskill us : user.getUserSubskills()) {
                if (us.getSubskill() != null) {
                    SubSkill subSkillDTO = new SubSkill();
                    subSkillDTO.setId(us.getSubskill().getId());
                    subSkillDTO.setName(us.getSubskill().getName());

                    Skill skillDTO = null;
                    if (us.getSkill() != null) {
                        skillDTO = new Skill();
                        skillDTO.setId(us.getSkill().getId());
                        skillDTO.setSkillName(us.getSkill().getSkillName());
                    }

                    UserSubskillDTO userSubskillDTO = new UserSubskillDTO();
                    userSubskillDTO.setId(us.getId());
                    userSubskillDTO.setSkill(skillDTO);
                    userSubskillDTO.setSubskill(subSkillDTO);

                    subskillDTOs.add(userSubskillDTO);
                }
            }
            dto.setUserSubskills(subskillDTOs);
        }*/

        // ===== Wallet =====
        if (user.getWallet() != null) {
            WalletDTO walletDTO = new WalletDTO();
            walletDTO.setWalletId(user.getWallet().getWalletId());
            walletDTO.setBalance(user.getWallet().getBalance());
            walletDTO.setUpdatedAt(user.getWallet().getUpdatedAt());
            dto.setWallet(walletDTO);
        }

        return dto;
    }

    public UserDetailsDTO viewUserProfile(String viewerUserId, String targetUserId) {
        logger.info("Viewer:{} requested profile of:{}", viewerUserId, targetUserId);
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null){
            logger.warn("Viewer not found for userId:{}",viewerUserId);
            throw new UserNotFoundException("Viewer not found");
        }
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        if (target== null){
            logger.warn("Target user not found for userId:{}",targetUserId);
            throw new UserNotFoundException("Target user not found");

        }


        Wallet viewerWallet = walletRepository.findByUserDetails_Id(viewer.getId());
        if (viewerWallet == null) {
            logger.warn("Wallet not found for viewer:{}",viewerUserId);
            throw new WalletNotFoundException("Wallet not found for viewer");
        }

        String viewerCountry = viewer.getAddress() != null ? viewer.getAddress().getCountryCode() : "";
        String targetCountry = target.getAddress() != null ? target.getAddress().getCountryCode() : "";

        boolean viewerIsIndian = "India".equalsIgnoreCase(viewerCountry.trim());
        boolean targetIsIndian = "India".equalsIgnoreCase(targetCountry.trim());

        // Deduction logic
        if (viewerIsIndian && targetIsIndian) {
            if (viewerWallet.getBalance() < 10) {
                logger.warn("Insufficient wallet balance for viewer:{} Current balance:{} Required:10",viewerUserId,viewerWallet.getBalance());
                throw new InsufficientBalanceException("Need at least ₹10 to view Indian profiles. ");
                }
                viewerWallet.setBalance(viewerWallet.getBalance() - 10);
                 logger.info("₹10 deducted from viewer:{} Remaining balance:{}",viewerUserId, viewerWallet.getBalance());



        } else if (viewerIsIndian && !targetIsIndian) {
            if (viewerWallet.getBalance() < 20) {
                logger.warn("Insufficient wallet balance for viewer:{} Current balance:{} Required:20",viewerUserId,viewerWallet.getBalance());
                throw new InsufficientBalanceException("Need at least ₹20 to view foreigner profiles.");
            }
            viewerWallet.setBalance(viewerWallet.getBalance() - 20);

        } else if (!viewerIsIndian && targetIsIndian) {
            if (viewerWallet.getBalance() < 1){
                logger.warn("Insufficient wallet balance for viewer:{} Current balance:{} Required:$1", viewerUserId, viewerWallet.getBalance());
                throw new InsufficientBalanceException("Need at least $1 to view Indian profiles.");
            }
            viewerWallet.setBalance(viewerWallet.getBalance() - 1);
            logger.info("$1 deducted from viewer:{} Remaining balance:{}", viewerUserId, viewerWallet.getBalance());
        } else {
            if (viewerWallet.getBalance() < 20) {
                logger.warn("Insufficient wallet balance for viewer:{} Current balance:{} Required:$20", viewerUserId, viewerWallet.getBalance());
                throw new InsufficientBalanceException("Need at least $20 to view foreigner profiles.");
            }
            viewerWallet.setBalance(viewerWallet.getBalance() - 20);
            logger.info("$20 deducted from viewer:{} Remaining balance:{}", viewerUserId, viewerWallet.getBalance());
        }

        walletRepository.save(viewerWallet);
        logger.info("Wallet deducted successfully.Remaining balance:{} for viewer:{}",viewerWallet.getBalance(),viewerUserId);

        if (viewerWallet.getBalance() <= 50
                && viewerWallet.getBalance() > 0) {

            UserNotification notification =
                    new UserNotification();

            notification.setReceiver(viewer);

            notification.setFlag("N");

            notification.setMessage(
                    "⚠️ Your wallet balance is low. Remaining balance: ₹"
                            + viewerWallet.getBalance()
                            + ". Please recharge soon."
            );

            userNotificationRepository.save(notification);
        }





        // ✅ Insert view record
        ViewCount vc = new ViewCount();
        vc.setViewer(viewer);
        vc.setViewed(target);
        vc.setViewedAt(LocalDateTime.now());
        viewCountRepository.save(vc);
        logger.info("Profile view recorded. Viewer:{} Target:{}", viewerUserId,targetUserId);

        // ✅ Return DTO with counts
        UserDetailsDTO dto = mapToUserMoreInfoDTO(target);
        dto.setViewsReceived(viewCountRepository.countByViewed(target));
        dto.setViewsMade(viewCountRepository.countByViewer(viewer));

        return dto;
    }

    public long getViewsMade(String viewerUserId) {
        logger.info("Fetching views made count for viewer:{}",viewerUserId);
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) {
            logger.warn("Viewer not found for userId:{}",viewerUserId);
            throw new UserNotFoundException("Viewer not found");
        }
        long count=viewCountRepository.countByViewer(viewer);
        logger.info("Views made count:{} for viewer:{}",count,viewerUserId);
        return count;
    }

   /* private void generateNotifications(UserDetails newUser) {
        logger.info("Generating notifications for userId:{}",newUser.getUserId());

        if (newUser.getUserSkill() == null ||
                newUser.getUserSkill().getSkill() == null) {
            return;
        }
        Long skillId = newUser.getUserSkill().getSkill().getId();
        List<UserSkill> userSkills = userSkillRepository.findBySkill_Id(skillId);
        for (UserSkill us : userSkills) {
            UserDetails matchedUser = us.getUserDetails();
            // Skip same user
            if (matchedUser.getId().equals(newUser.getId())) {
                continue;
            }
            // Skip same role
            if (matchedUser.getRole() != null &&
                    newUser.getRole() != null &&
                    matchedUser.getRole()
                            .getRoleName()
                            .equalsIgnoreCase(
                                    newUser.getRole().getRoleName())) {

                continue;
            }
            UserNotification notification = new UserNotification();
            notification.setReceiver(matchedUser);
            notification.setTargetUser(newUser);
            notification.setFlag("N");
            userNotificationRepository.save(notification);
            logger.info("Notification generated for receiver:{}", matchedUser.getUserId());
        }

    }*/

    public List<NotificationDTO> getNotifications(String receiverUserId) {
        logger.info("Fetching notifications receiver:{}",receiverUserId);

        List<UserNotification> notifications =
                userNotificationRepository
                        .findByReceiver_UserIdAndFlag(
                                receiverUserId,
                                "N"
                        );
        if (notifications.isEmpty()){
            logger.info("No notifications found for receiver:{}",receiverUserId);
        }

        List<NotificationDTO> result = new ArrayList<>();

        for (UserNotification notification : notifications) {
            NotificationDTO dto = new NotificationDTO();
            if(notification.getTargetUser() !=null){
                    dto.setTargetUserId(notification.getTargetUser().getUserId());

//                    dto.setRole(notification.getTargetUser().getRole().getRoleName());
                    dto.setProfilePhoto(notification.getTargetUser().getProfilePhoto());
                }
            result.add(dto);
            }
        logger.info("Notifications fetched successfully. Count:{} receiver:{}", result.size(), receiverUserId);

        return result;
    }
    public void consumeNotification(Long notificationId) {
        UserNotification notification = userNotificationRepository
                        .findById(notificationId)
                        .orElseThrow(() -> {
                                    logger.warn("Notification not found. notificationId:{}", notificationId);
                                    return new NotificationNotFoundException("Notification not found");
                                });
        notification.setFlag("Y");
        userNotificationRepository.save(notification);
    }











}



