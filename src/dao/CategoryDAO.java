package dao;

import model.Category;
import util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 物品类别表 DAO */
public class CategoryDAO {

    public List<Category> list() throws SQLException {
        String sql = "SELECT * FROM category ORDER BY id";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> list = new ArrayList<>();
            while (rs.next()) list.add(new Category(rs.getInt("id"), rs.getString("name")));
            return list;
        }
    }

    public Category findById(int id) throws SQLException {
        String sql = "SELECT * FROM category WHERE id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Category(rs.getInt("id"), rs.getString("name")) : null;
            }
        }
    }

    public boolean insert(String name) throws SQLException {
        String sql = "INSERT INTO category(name) VALUES (?)";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            return ps.executeUpdate() == 1;
        }
    }

    /** 类别下仍有物品时删除会违反外键约束，调用前请先用 itemCount 检查 */
    public int itemCount(int categoryId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM item WHERE category_id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM category WHERE id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() == 1;
        }
    }
}
