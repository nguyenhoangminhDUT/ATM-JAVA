package dao;

import exception.TransactionFailedException;
import model.AtmVault;

/**
 * Chuong 4 (Interface) & Chuong 9 (JDBC):
 * Giao dien quan ly ket tien ATM trong co so du lieu.
 */
public interface IAtmVaultDAO {

    AtmVault getVault() throws TransactionFailedException;

    void updateVault(AtmVault vault) throws TransactionFailedException;
}
