package com.example.demo.entity;

public class Project {
    private int id;              //补sql的运用
    private String name;
    private int total;
    private int available;//一开始全在可用里
    private int frozen;
    private int used;

    public Project(String name, int total) {
        if (total <= 0) {
            System.out.println("预算你要小于零？我给你点天地银行的要不要");
            return;
        }
        this.name = name;
        //初始的钱
        this.total = total;
        this.available = total;
        this.frozen = 0;
        this.used = 0;
    }
    //全参构造     装sql中补充的
    // 给 DAO 从数据库还原对象用
    public Project(int id, String name, int total, int available, int frozen, int used) {
        this.id = id;
        this.name = name;
        this.total = total;
        this.available = available;
        this.frozen = frozen;
        this.used = used;
    }

    public int getId() {
        return id;
    }

    // 让 Jackson 序列化时能把项目名输出成 JSON 的 name 字段
    public String getName() {
        return name;
    }


    public int getAvailable(){
        return available;
    }
    public int getFrozen(){
        return frozen;
    }
    public int getUsed(){
        return used;
    }
    public int getTotal(){
        return total;
    }

    //1.冻结；提交时使用
    //用boolean来确定目前申请的冻结是否成功
    public boolean freeze(int amount) {
        if (amount <= 0) {
            System.out.println("你申请的金额小于等于零，冻结失败");
            return false;
        }
        if (amount > available) {
            System.out.println("你申请的金额大于可用金额，冻结失败");
            return false;
        }
        //冻结的是项目请求的
        //现在的可用是留给别的项目的
        available = available - amount;
        //后来冻结的是前面冻结的加上现在申请的
        frozen = frozen + amount;
        return true;
    }

    //2.释放
    //还回来的钱（不给用的）
    public boolean release(int amount) {
        if (amount < 0) {
            System.out.println("你失败了");
            return false;
        }
        //拿回来的钱不能大于目前冻结的
        if (amount > frozen) {
            System.out.println("失败 （好无奈）");
            return false;
        }
        frozen = frozen - amount;
        available = available + amount;
        return true;
    }

    //3.结算 财务登记实际用了多少钱
    //同意给的和实际用到的
    public boolean settle(int ApproveAmount, int ActualAmount) {
        if (ApproveAmount <= 0 || ActualAmount > ApproveAmount) {
            System.out.println("批准金额不合法");
            return false;
        }
        if (ActualAmount < 0 || ActualAmount > ApproveAmount) {
            System.out.println("实际花费必须在 0 到批准金额之间");
            return false;
        }
        frozen = frozen - ApproveAmount;
        used = used + ActualAmount;
        available = available + (ApproveAmount - ActualAmount);
        return true;
    }

    //4.检查一下钱守恒
    public boolean check() {
        return total == available + frozen + used && available >= 0 && frozen >= 0 && used >= 0;
    }
    //5.打印检查
    @Override
    public String toString(){
        return "["+name+"] 可用="+available
                +" 冻结="+ frozen +" 已使用="+used
                + " 校验=" + (check() ? "通过" : "失败");//三目运算输出有没有问题
    }
}
