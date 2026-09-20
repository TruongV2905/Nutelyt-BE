package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.model.request.AdminUserPageRequest;
import com.nqt.nutelyt_be.specification.UserSpecification;
import org.junit.jupiter.api.*;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AdminDashboardRepositoryTest {
    @Test
    void databaseAggregatesOnlyPaidOrdersInsideHalfOpenRangeAndFiltersUsers() {
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new DriverManagerDataSource("jdbc:h2:mem:admin-dashboard;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        factory.setPackagesToScan("com.nqt.nutelyt_be.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "create-drop",
                "hibernate.jdbc.time_zone", "Asia/Ho_Chi_Minh"));
        factory.afterPropertiesSet();
        try {
            var emf = factory.getObject();
            assertNotNull(emf);
            var em = SharedEntityManagerCreator.createSharedEntityManager(emf);
            var repositories = new JpaRepositoryFactory(em);
            var orders = repositories.getRepository(MembershipOrderRepository.class);
            var users = repositories.getRepository(UserRepository.class);
            var tx = new TransactionTemplate(new JpaTransactionManager(emf));
            tx.executeWithoutResult(status -> {
                User user = users.saveAndFlush(User.builder().email("client@example.com").fullName("Literal % Client")
                        .password("test-hash").role(Role.CLIENT).gender(Gender.UNKNOWN).status(UserStatus.ACTIVE).build());
                users.saveAndFlush(User.builder().email("admin@example.com").fullName("Admin")
                        .password("test-hash").role(Role.ADMIN).gender(Gender.UNKNOWN).status(UserStatus.ACTIVE).build());
                Instant start = Instant.parse("2026-09-19T17:00:00Z");
                Instant end = Instant.parse("2026-09-20T17:00:00Z");
                orders.save(order(user, MembershipOrderStatus.PAID, start, 59000L, "VND"));
                orders.save(order(user, MembershipOrderStatus.PAID, end.minusSeconds(1), 590000L, "VND"));
                orders.save(order(user, MembershipOrderStatus.PAID, start.minusSeconds(1), 100L, "VND"));
                orders.save(order(user, MembershipOrderStatus.PAID, end, 100L, "VND"));
                orders.save(order(user, MembershipOrderStatus.PENDING, start, 100L, "VND"));
                orders.save(order(user, MembershipOrderStatus.EXPIRED, start, 100L, "VND"));
                orders.save(order(user, MembershipOrderStatus.CANCELLED, start, 100L, "VND"));
                orders.save(order(user, MembershipOrderStatus.PAID, start, 100L, "USD"));
                orders.flush();
                var total = orders.revenue(start, end);
                assertEquals(649000L, total.totalRevenue());
                assertEquals(2L, total.paidOrders());
                assertEquals(0L, orders.revenue(end.plusSeconds(1), end.plusSeconds(2)).totalRevenue());

                var filter = new AdminUserPageRequest();
                filter.setSearch("%");
                filter.setRole(Role.CLIENT);
                filter.setStatus(UserStatus.ACTIVE);
                assertEquals(1, users.findAll(UserSpecification.filter(filter)).size());
                filter.setSearch("CLIENT@EXAMPLE");
                assertEquals(1, users.findAll(UserSpecification.filter(filter)).size());
                filter.setStatus(UserStatus.BANNED);
                assertTrue(users.findAll(UserSpecification.filter(filter)).isEmpty());
                assertTrue(users.existsByIdAndStatus(user.getId(), UserStatus.ACTIVE));
            });
        } finally {
            factory.destroy();
        }
    }

    private MembershipOrder order(User user, MembershipOrderStatus status, Instant paidAt, long amount, String currency) {
        return MembershipOrder.builder().orderCode(UUID.randomUUID().toString()).user(user)
                .planCode(MembershipPlanCode.PREMIUM_MONTHLY).amount(amount).currency(currency).status(status)
                .createdAt(paidAt.minusSeconds(60)).expiresAt(paidAt.plusSeconds(900)).paidAt(paidAt).build();
    }
}
