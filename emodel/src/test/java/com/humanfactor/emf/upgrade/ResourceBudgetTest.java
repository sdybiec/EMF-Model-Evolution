package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The pre-flight size guard: within budget passes; over budget warns (proceeds) or refuses per policy. */
class ResourceBudgetTest {

	@Test
	void unlimitedAllowsAnySize() {
		ResourceBudget.Decision d = ResourceBudget.unlimited().evaluate(Long.MAX_VALUE);
		assertTrue(d.isAllowed());
		assertFalse(d.isWarning());
		assertNull(d.getMessage());
	}

	@Test
	void withinLimitPasses() {
		ResourceBudget budget = ResourceBudget.of(ResourceBudget.Policy.REFUSE, 1000);
		ResourceBudget.Decision d = budget.evaluate(1000); // boundary is inclusive
		assertTrue(d.isAllowed());
		assertFalse(d.isWarning());
	}

	@Test
	void refusePolicyRejectsOverLimit() {
		ResourceBudget budget = ResourceBudget.of(ResourceBudget.Policy.REFUSE, 1000);
		ResourceBudget.Decision d = budget.evaluate(1001);
		assertFalse(d.isAllowed());
		assertTrue(d.getMessage().contains("over the"));
	}

	@Test
	void warnPolicyAllowsOverLimitButFlags() {
		ResourceBudget budget = ResourceBudget.of(ResourceBudget.Policy.WARN, 1000);
		ResourceBudget.Decision d = budget.evaluate(5000);
		assertTrue(d.isAllowed());
		assertTrue(d.isWarning());
		assertTrue(d.getMessage().contains("over the"));
	}

	@Test
	void offOrNonPositiveLimitYieldsUnlimited() {
		assertEquals(ResourceBudget.Policy.OFF, ResourceBudget.of(ResourceBudget.Policy.OFF, 10).getPolicy());
		assertEquals(ResourceBudget.Policy.OFF, ResourceBudget.of(ResourceBudget.Policy.REFUSE, 0).getPolicy());
		assertTrue(ResourceBudget.of(ResourceBudget.Policy.REFUSE, -1).evaluate(Long.MAX_VALUE).isAllowed());
	}

	@Test
	void parsePolicyIsTolerantAndValidated() {
		assertEquals(ResourceBudget.Policy.OFF, ResourceBudget.parsePolicy(null));
		assertEquals(ResourceBudget.Policy.OFF, ResourceBudget.parsePolicy("  "));
		assertEquals(ResourceBudget.Policy.WARN, ResourceBudget.parsePolicy("warn"));
		assertEquals(ResourceBudget.Policy.REFUSE, ResourceBudget.parsePolicy("REFUSE"));
		assertThrows(IllegalArgumentException.class, () -> ResourceBudget.parsePolicy("nonsense"));
	}
}
