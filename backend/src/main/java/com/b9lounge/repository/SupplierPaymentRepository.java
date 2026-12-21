package com.b9lounge.repository;

import com.b9lounge.entity.SupplierPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {
    List<SupplierPayment> findBySupplierIdOrderByPaymentDateDesc(Long supplierId);

    @Query("select coalesce(sum(sp.amount), 0) from SupplierPayment sp where sp.supplierId = :supplierId")
    BigDecimal sumPaidForSupplier(@Param("supplierId") Long supplierId);
}
