package io.github.moulberry.notenoughupdates.compat;

/** Remplace le CallbackInfoReturnable de Mixin pour le code porte tel quel : on lit ensuite la valeur posee. */
public class CallbackInfoReturnable<T> {
	private T value;
	private boolean set;

	public void setReturnValue(T value) {
		this.value = value;
		this.set = true;
	}

	public boolean isSet() { return set; }

	public T getReturnValue() { return value; }
}
