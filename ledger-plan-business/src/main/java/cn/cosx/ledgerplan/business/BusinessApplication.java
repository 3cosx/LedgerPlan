package cn.cosx.ledgerplan.business;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableDubbo(scanBasePackages = "cn.cosx.ledgerplan.business.rpc")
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
