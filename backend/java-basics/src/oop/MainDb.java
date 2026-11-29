package oop;

import java.sql.Connection;
import java.sql.SQLException;

public class MainDb {
    public static void main(String[] args) throws Exception {
        ProjectDao projectDao = new ProjectDao();
        ApplicationDao appDao = new ApplicationDao();

        // 如果传了 rollback 参数，只跑回滚演示

        try (Connection conn = JdbcUtil.getConnection()) {

            if (args.length > 0 && args[0].equals("rollback")) {
                rollbackDemo(conn, projectDao);
                return;
            }

            // 1. 看现在有多少钱（SELECT project）
            System.out.println("初始: " + projectDao.findById(conn, 1));

            // 2. 新建一张申请单（INSERT application），拿到新 id
            int appId = appDao.insert(conn, 1, 1, "传感器采购", 600);
            System.out.println("新申请 id = " + appId);

            // 3. 提交
            conn.setAutoCommit(false);
            try {
                projectDao.updateMoney(conn, 1, -600, +600, 0);
                appDao.updateStatus(conn, appId, "PENDING_L1");
                conn.commit();
                System.out.println("提交成功");
            } catch (SQLException e) {
                conn.rollback();
                System.out.println("提交失败，已回滚：" + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
            System.out.println("提交后: " + projectDao.findById(conn, 1));

// 4. 批准 500
            conn.setAutoCommit(false);
            try {
                projectDao.updateMoney(conn, 1, +100, -100, 0);
                appDao.updateStatus(conn, appId, "APPROVED");
                conn.commit();
                System.out.println("批准成功");
            } catch (SQLException e) {
                conn.rollback();
                System.out.println("批准失败，已回滚：" + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
            System.out.println("批准后: " + projectDao.findById(conn, 1));


            // 5. 结算 460
            conn.setAutoCommit(false);
            try {
                projectDao.updateMoney(conn, 1, +40, -500, +460);
                appDao.updateStatus(conn, appId, "SETTLED");
                conn.commit();
                System.out.println("结算成功");
            } catch (SQLException e) {
                conn.rollback();
                System.out.println("结算失败，已回滚：" + e.getMessage());
            } finally {
                conn.setAutoCommit(true);
            }
            System.out.println("结算后: " + projectDao.findById(conn, 1));

        }

    }
    static void rollbackDemo(Connection conn, ProjectDao projectDao) throws SQLException {
        conn.setAutoCommit(false);
        try {
            projectDao.updateMoney(conn, 1, -600, +600, 0);          // 第一条：改钱
            conn.createStatement()
                    .executeUpdate("UPDATE project SET no_such_column = 1"); // 第二条：故意失败
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            System.out.println("已回滚：" + e.getMessage());
        } finally {
            conn.setAutoCommit(true);
        }
        System.out.println("回滚后: " + projectDao.findById(conn, 1));
    }

}



/*            // 3. 提交：冻结 600（改 project 表）+ 改状态（改 application 表）
            projectDao.updateMoney(conn, 1, -600, +600, 0);
            appDao.updateStatus(conn, appId, "PENDING_L1");

            // 4. 再看钱
            System.out.println("提交后: " + projectDao.findById(conn, 1));*/


/*            // 5. 批准 500：申请 600 只批 500，多的 100 退回可用
            projectDao.updateMoney(conn, 1, +100, -100, 0);
            appDao.updateStatus(conn, appId, "APPROVED");
            System.out.println("批准后: " + projectDao.findById(conn, 1));


               // 6. 结算 460：冻结的 500 结清，实花 460，没花完的 40 退回
            projectDao.updateMoney(conn, 1, +40, -500, +460);
            appDao.updateStatus(conn, appId, "SETTLED");
            System.out.println("结算后: " + projectDao.findById(conn, 1));*/
