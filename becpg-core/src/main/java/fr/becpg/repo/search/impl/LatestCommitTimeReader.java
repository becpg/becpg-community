/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG. 
 *  
 * This file is part of beCPG 
 *  
 * beCPG is free software: you can redistribute it and/or modify 
 * it under the terms of the GNU Lesser General Public License as published by 
 * the Free Software Foundation, either version 3 of the License, or 
 * (at your option) any later version. 
 *  
 * beCPG is distributed in the hope that it will be useful, 
 * but WITHOUT ANY WARRANTY; without even the implied warranty of 
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 * GNU Lesser General Public License for more details. 
 *  
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.search.impl;

import java.util.Optional;

import org.alfresco.repo.domain.node.NodeDAO;
import org.alfresco.repo.domain.node.Transaction;
import org.alfresco.service.transaction.TransactionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Reads the commit time of the latest transaction of the repository (max commit time of
 * {@code alf_transaction}), as the Solr tracking component does.
 */
@Component("latestCommitTimeReader")
public class LatestCommitTimeReader {

    private final NodeDAO nodeDAO;

    private final TransactionService transactionService;

    /**
     * Creates the reader.
     *
     * @param nodeDAO the node DAO reading the transaction table
     * @param transactionService gives the read-only transaction the query runs in
     */
    @Autowired
    public LatestCommitTimeReader(@Qualifier("nodeDAO") NodeDAO nodeDAO, @Qualifier("TransactionService") TransactionService transactionService) {
        this.nodeDAO = nodeDAO;
        this.transactionService = transactionService;
    }

    /**
     * Gives the commit time of the latest transaction.
     *
     * @return the commit time in epoch milliseconds, or 0 when the repository holds no transaction
     */
    public long readLatestCommitTime() {
        Long commitTime = transactionService.getRetryingTransactionHelper().doInTransaction(nodeDAO::getMaxTxnCommitTime, true, false);
        return commitTime != null ? commitTime : 0L;
    }

    /**
     * Gives the commit time of a committed transaction, read in a new transaction so that the commit is seen whatever
     * the isolation of the calling one.
     *
     * @param transactionId the id of the transaction ({@code alf_transaction.id})
     * @return the commit time in epoch milliseconds, empty when the transaction is unknown
     */
    public Optional<Long> readCommitTime(long transactionId) {
        Transaction transaction = transactionService.getRetryingTransactionHelper().doInTransaction(() -> nodeDAO.getTxnById(transactionId), true, true);
        return Optional.ofNullable(transaction).map(Transaction::getCommitTimeMs);
    }

    /**
     * Gives the id of the current transaction, when it has written something.
     *
     * @return the transaction id, empty when the current transaction wrote nothing
     */
    public Optional<Long> readCurrentTransactionId() {
        return Optional.ofNullable(nodeDAO.getCurrentTransactionId(false));
    }
}
