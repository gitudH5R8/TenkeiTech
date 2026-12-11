/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.integration.quantum;

import com.tenkeitech.ae.AutomaticCatalystNotices;

public interface QuantumCpuSource {

    QuantumOrderContext tenkeitech$quantumOrder();

    AutomaticCatalystNotices tenkeitech$catalystNotices();
}
