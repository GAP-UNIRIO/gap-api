package com.gap.api.Service;

import com.gap.api.Model.DTO.OrderTypeAvailabilityResponse;
import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrderTypeAvailability;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.CourseRepository;
import com.gap.api.Repository.OrderTypeAvailabilityRepository;
import com.gap.api.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Abertura e fechamento dos tipos de solicitação por curso (secretaria), feitos pelo administrador.
 * Substitui a validação automática por calendário: como os prazos variam, quem decide a janela é a
 * administração de cada secretaria.
 */
@Service
@RequiredArgsConstructor
public class OrderTypeAvailabilityService {

    private static final Logger log = LoggerFactory.getLogger(OrderTypeAvailabilityService.class);
    private static final HttpStatusCode UNPROCESSABLE_ENTITY = HttpStatusCode.valueOf(422);

    private final OrderTypeAvailabilityRepository repository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<OrderTypeAvailabilityResponse> findAll(Long courseId) {
        Course course = getCourse(courseId);
        Map<Order.OrderType, OrderTypeAvailability> configured = repository.findAllByCourse_Id(course.getId()).stream()
                .collect(Collectors.toMap(OrderTypeAvailability::getOrderType, Function.identity()));
        return Arrays.stream(Order.OrderType.values())
                .map(type -> toResponse(course.getId(), type, configured.get(type)))
                .toList();
    }

    @Transactional
    public OrderTypeAvailabilityResponse update(Long courseId, Order.OrderType orderType, boolean open,
                                                String authenticatedEmail) {
        Course course = getCourse(courseId);
        User administrator = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        OrderTypeAvailability availability = repository.findByCourse_IdAndOrderType(course.getId(), orderType)
                .orElseGet(() -> {
                    OrderTypeAvailability created = new OrderTypeAvailability();
                    created.setCourse(course);
                    created.setOrderType(orderType);
                    return created;
                });
        availability.setOpen(open);
        availability.setUpdatedAt(ZonedDateTime.now(clock));
        availability.setUpdatedBy(administrator);
        OrderTypeAvailability saved = repository.save(availability);
        log.info("Order type {} {} for course {} by user {}", orderType, open ? "opened" : "closed",
                course.getId(), administrator.getId());
        return toResponse(course.getId(), orderType, saved);
    }

    /** Recusa a abertura quando o tipo está fechado no curso do aluno; sem curso, a regra não se aplica. */
    @Transactional(readOnly = true)
    public void assertOpen(Course course, Order.OrderType orderType) {
        if (course == null || course.getId() == null) {
            return;
        }
        boolean closed = repository.findByCourse_IdAndOrderType(course.getId(), orderType)
                .map(availability -> !availability.isOpen())
                .orElse(false);
        if (closed) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,
                    "As solicitações do tipo " + orderType + " estão fechadas no momento para o curso "
                            + course.getName() + ".");
        }
    }

    private Course getCourse(Long courseId) {
        return courseRepository.findById(courseId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Curso não encontrado: " + courseId));
    }

    private OrderTypeAvailabilityResponse toResponse(Long courseId, Order.OrderType type,
                                                     OrderTypeAvailability availability) {
        if (availability == null) {
            return new OrderTypeAvailabilityResponse(courseId, type, true, null);
        }
        return new OrderTypeAvailabilityResponse(courseId, type, availability.isOpen(), availability.getUpdatedAt());
    }
}
