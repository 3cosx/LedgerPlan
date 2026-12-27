package cn.cosx.ledgerplan.business;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableDubbo(scanBasePackages = "cn.cosx.ledgerplan.business.rpc")
@SpringBootApplication
@MapperScan({
        "cn.cosx.ledgerplan.business.account.domain.mapper",
        "cn.cosx.ledgerplan.business.budget.domain.mapper",
        "cn.cosx.ledgerplan.business.ledger.domain.mapper",
        "cn.cosx.ledgerplan.business.plan.persistence",
        "cn.cosx.ledgerplan.business.transaction.persistence",
        "cn.cosx.ledgerplan.business.category.domain.mapper"
})
public class BusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusinessApplication.class, args);
    }
}
