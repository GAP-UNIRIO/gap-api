package com.gap.api.Integration;

import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.CourseRepository;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.OrderSensitiveDataRepository;
import com.gap.api.Repository.OrgUnitRepository;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.Interface.IStorageService;
import com.gap.api.Service.OrderProtocolService;
import com.gap.api.Service.OrderSensitiveDataService;
import com.gap.api.Service.OrderTypeAvailabilityService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class OrderOpeningRulesIntegrationTest {

    @Autowired private OrderProtocolService protocolService;
    @Autowired private OrderSensitiveDataService sensitiveDataService;
    @Autowired private OrderTypeAvailabilityService availabilityService;
    @Autowired private OrderSensitiveDataRepository sensitiveDataRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private OrgUnitRepository orgUnitRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TransactionTemplate transactionTemplate;
    @MockitoBean private IStorageService storageService;

    @Test
    @DisplayName("@spec:AC-225 sequencial do protocolo é independente por curso e reinicia a cada ano")
    void nextProtocol_sequenceIsPerCourseAndYear() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        OrgUnit department = department(suffix);
        Course first = course("Protocolo A " + suffix, "A" + suffix, department);
        Course second = course("Protocolo B " + suffix, "B" + suffix, department);

        assertEquals("2026-A" + suffix + "-000001", protocolService.nextProtocol(first, 2026));
        assertEquals("2026-A" + suffix + "-000002", protocolService.nextProtocol(first, 2026));
        assertEquals("2026-B" + suffix + "-000001", protocolService.nextProtocol(second, 2026));
        assertEquals("2027-A" + suffix + "-000001", protocolService.nextProtocol(first, 2027));

        jdbcTemplate.update("DELETE FROM protocol_counters WHERE course_id IN (?, ?)", first.getId(), second.getId());
        courseRepository.delete(first);
        courseRepository.delete(second);
        orgUnitRepository.delete(department);
    }

    @Test
    @DisplayName("@spec:AC-226 curso sem sigla gera protocolo com C seguido do id do curso")
    void nextProtocol_courseWithoutAcronym_usesCourseIdCode() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        OrgUnit department = department(suffix);
        Course course = course("Sem sigla " + suffix, null, department);

        assertEquals("2026-C" + course.getId() + "-000001", protocolService.nextProtocol(course, 2026));

        jdbcTemplate.update("DELETE FROM protocol_counters WHERE course_id = ?", course.getId());
        courseRepository.delete(course);
        orgUnitRepository.delete(department);
    }

    @Test
    @DisplayName("@spec:AC-230 fechar um tipo em um curso não fecha o mesmo tipo em outro curso")
    void assertOpen_closingIsPerCourse() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        OrgUnit department = department(suffix);
        Course closedCourse = course("Fechado " + suffix, "F" + suffix, department);
        Course openCourse = course("Aberto " + suffix, "O" + suffix, department);
        User admin = new User();
        admin.setName("Admin abertura");
        admin.setEmail("availability-" + suffix + "@example.test");
        User savedAdmin = userRepository.saveAndFlush(admin);

        availabilityService.update(closedCourse.getId(), Order.OrderType.TRANCAMENTO_DE_MATRICULA, false,
                savedAdmin.getEmail());

        assertThrows(ResponseStatusException.class,
                () -> availabilityService.assertOpen(closedCourse, Order.OrderType.TRANCAMENTO_DE_MATRICULA));
        assertDoesNotThrow(() -> availabilityService.assertOpen(openCourse, Order.OrderType.TRANCAMENTO_DE_MATRICULA));

        jdbcTemplate.update("DELETE FROM order_type_availability WHERE course_id = ?", closedCourse.getId());
        userRepository.delete(savedAdmin);
        courseRepository.delete(closedCourse);
        courseRepository.delete(openCourse);
        orgUnitRepository.delete(department);
    }

    @Test
    @DisplayName("@spec:AC-234 dados sensíveis ficam em order_sensitive_data e não em orders.extra_data")
    void store_persistsSensitiveDataInSeparateTable() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        OrgUnit department = department(suffix);
        Course course = course("Sensível " + suffix, "S" + suffix, department);
        User user = new User();
        user.setName("Aluno sensível");
        user.setEmail("sensitive-" + suffix + "@example.test");
        user.setCourse(course);
        User savedUser = userRepository.saveAndFlush(user);

        Long orderId = transactionTemplate.execute(status -> {
            Order order = new Order();
            order.setUser(savedUser);
            order.setOrderType(Order.OrderType.REGIME_EXCEPCIONAL_DE_APRENDIZAGEM);
            order.setExtraData(Map.of("period", "2026.2"));
            Order saved = orderRepository.save(order);
            sensitiveDataService.store(saved, Map.of("medicalJustification", "atestado"));
            return saved.getId();
        });

        assertEquals("atestado", sensitiveDataRepository.findById(orderId).orElseThrow()
                .getData().get("medicalJustification"));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT extra_data ->> 'medicalJustification' FROM orders WHERE id = ?", String.class, orderId));

        orderRepository.deleteById(orderId);
        assertTrue(sensitiveDataRepository.findById(orderId).isEmpty(),
                "excluir a solicitação remove os dados sensíveis (cascade)");
        userRepository.delete(savedUser);
        courseRepository.delete(course);
        orgUnitRepository.delete(department);
    }

    private OrgUnit department(String suffix) {
        OrgUnit department = new OrgUnit();
        department.setName("Departamento protocolo " + suffix);
        department.setType(OrgUnit.OrgUnitType.DEPARTAMENTO);
        return orgUnitRepository.saveAndFlush(department);
    }

    private Course course(String name, String acronym, OrgUnit department) {
        Course course = new Course();
        course.setName(name);
        course.setAcronym(acronym);
        course.setDepartment(department);
        return courseRepository.saveAndFlush(course);
    }
}
