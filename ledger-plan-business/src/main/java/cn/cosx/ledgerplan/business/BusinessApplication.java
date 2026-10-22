package cn.cosx.ledgerplan.business;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan({
        "cn.cosx.ledgerplan.business.ledger.domain.mapper",
        "cn.cosx.ledgerplan.business.transaction.domain.mapper",
        "cn.cosx.ledgerplan.business.category.domain.mapper"
})
public class BusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusinessApplication.class, args);
    }
}
