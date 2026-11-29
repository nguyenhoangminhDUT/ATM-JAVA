package dao;

import exception.TransactionFailedException;
import io.SystemLogger;
import model.AtmVault;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Chuong 9 (JDBC): Doc va cap nhat tien trong ket ATM (bang atm_vault).
 */
public class AtmVaultDAOImpl implements IAtmVaultDAO {
    private static final int DEFAULT_VAULT_ID = 1;

    @Override
    public AtmVault getVault() throws TransactionFailedException {
        String sql = "SELECT total_cash, count_500k, count_200k, count_100k, count_50k FROM atm_vault WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, DEFAULT_VAULT_ID);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    AtmVault vault = new AtmVault(
                            rs.getInt("count_500k"),
                            rs.getInt("count_200k"),
                            rs.getInt("count_100k"),
                            rs.getInt("count_50k")
                    );
                    vault.setTotalCash(rs.getDouble("total_cash"));
                    return vault;
                }
            }
        } catch (SQLException e) {
            SystemLogger.logError("Loi doc thong tin ket tien ATM: " + e.getMessage());
            throw new TransactionFailedException("Khong the doc trang thai ket tien ATM: " + e.getMessage());
        }
        return new AtmVault(0);
    }

    @Override
    public void updateVault(AtmVault vault) throws TransactionFailedException {
        String sql = "UPDATE atm_vault SET total_cash = ?, count_500k = ?, count_200k = ?, count_100k = ?, count_50k = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDouble(1, vault.getTotalCash());
            ps.setInt(2, vault.getCount500k());
            ps.setInt(3, vault.getCount200k());
            ps.setInt(4, vault.getCount100k());
            ps.setInt(5, vault.getCount50k());
            ps.setInt(6, DEFAULT_VAULT_ID);
            ps.executeUpdate();

            SystemLogger.logInfo("Cap nhat ket tien ATM trong DB: " + String.format("%,.0f VND", vault.getTotalCash()));
        } catch (SQLException e) {
            SystemLogger.logError("Loi cap nhat ket tien ATM: " + e.getMessage());
            throw new TransactionFailedException("Khong the cap nhat ket tien ATM: " + e.getMessage());
        }
    }
}
