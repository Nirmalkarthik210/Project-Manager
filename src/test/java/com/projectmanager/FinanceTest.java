package com.projectmanager;

import com.projectmanager.service.FinancialCalculationService;
import com.projectmanager.service.FinancialCalculationService.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FinanceTest {
    final FinancialCalculationService calc = new FinancialCalculationService(2);
    final LocalDate day = LocalDate.of(2026,1,1);
    final List<Project> projects = List.of(new Project(1,"A","House","Client",n(1000000),n(800000),"In Progress",false));
    static BigDecimal n(long value) { return BigDecimal.valueOf(value); }
    static void check(String expected, BigDecimal value) {
        assertEquals(0,new BigDecimal(expected).compareTo(value), "Expected "+expected+", got "+value);
    }
    Entry entry(Kind kind,long value) { return new Entry(1,1,day,kind,"","","","",n(value)); }

    @Test void creditsNeverOffsetOtherProjects() {
        var second=new Project(2,"B","Shop","Other",n(50000),n(40000),"Planned",false);
        var summary=calc.summarize(List.of(projects.getFirst(),second),
            List.of(entry(Kind.CONTRACT,1020000)),new Period(day,day));
        check("50000",summary.clientBalance());
        check("20000",summary.credit());
    }

    @Test void stagedPayments() {
        var entries = new ArrayList<>(List.of(entry(Kind.CONTRACT,300000),entry(Kind.EXPENSE,55000),
            entry(Kind.PAYMENT,35000),entry(Kind.EXPENSE,45000),entry(Kind.PAYMENT,45000)));
        var first = calc.summarize(projects,entries,new Period(day,day));
        check("300000",first.income());
        check("100000",first.expenses());
        check("80000",first.paid());
        check("20000",first.outstanding());
        check("220000",first.cashFlow());
        check("700000",first.clientBalance());
        check("700000",first.remaining());
        check("12.5",first.utilization());
        var later = day.plusDays(1);
        entries.add(new Entry(1,1,later,Kind.PAYMENT,"","","","",n(20000)));
        var second = calc.summarize(projects,entries,new Period(day,later));
        check("100000",second.expenses());
        check("100000",second.paid());
        check("0",second.outstanding());
        check("200000",second.cashFlow());
        check("-20000",calc.summarize(projects,entries,new Period(later,later)).cashFlow());
        entries.add(entry(Kind.OTHER,200));
        check("700000",calc.summarize(projects,entries,new Period(day,later)).clientBalance());
    }

    @Test void materialGrouping() {
        var cement = new Item("Cement",n(100),"Bags",n(350));
        var sand = new Item("Sand",n(10),"Tons",n(2000));
        check("55000",calc.invoice(List.of(cement,sand)));
        var groups = calc.group(List.of(new Purchase(1,day,"ABC Traders","1",cement),
            new Purchase(1,day," abc  TRADERS ","2",new Item("cement",n(50),"bags",n(360))),
            new Purchase(1,day,"ABC Traders","3",new Item("Cement",n(1),"Kg",n(10)))));
        assertEquals(2,groups.size());
        var bags = groups.get(new Group("ABC Traders","Cement","Bags"));
        check("53000",bags.amount());
        check("353.33",bags.average(2));
    }

    @Test void zeroBudgetAndInclusiveDates() {
        var project=new Project(1,"Zero","House","Client",n(500),n(0),"Planned",false);
        var data=List.of(new Entry(1,1,day.minusDays(1),Kind.EXPENSE,"Labor","","","",n(100)),
            new Entry(1,1,day,Kind.PAYMENT,"Cash","","","",n(40)),
            new Entry(1,1,day.plusDays(1),Kind.PAYMENT,"Cash","","","",n(60)));
        var result=calc.summarize(List.of(project),data,new Period(day,day));
        assertNull(result.utilization());
        check("-100",result.remaining());
        check("60",result.outstanding());
        check("-40",result.cashFlow());
        assertEquals(PaymentStatus.PARTIAL,PaymentStatus.of(n(100),result.paid()));
        assertEquals(ProjectStatus.PLANNED,project.state());
        assertThrows(IllegalArgumentException.class,()->PaymentStatus.of(n(100),n(101)));
    }

    @Test void precision() {
        var item = new Item("Block",n(1),"Units",new BigDecimal("1.005"));
        check("2.02",calc.invoice(List.of(item,item)));
        assertThrows(ArithmeticException.class, () -> calc.minor(new BigDecimal("0.001")));
        assertThrows(IllegalArgumentException.class, () -> new Item("Block",n(0),"Units",n(100)));
        assertNull(calc.summarize(List.of(),List.of(),new Period(day,day)).utilization());
    }
}
