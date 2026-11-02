package sample;

import java.util.Set;

public enum SomeEnumerationWithCtor {
	FOO(Set.of("foo")),
	BAR(Set.of("bar")),
	FOOBAR(Set.of("foo", "bar"));

	final Set<String> set;

	SomeEnumerationWithCtor(Set<String> set) {
		this.set = set;
	}
}
