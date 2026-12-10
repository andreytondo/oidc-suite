import { LitElement, html, css } from 'lit';
import { providers } from 'build-time-data';

export class QwcOidcSuiteProviders extends LitElement {
    static styles = css`
        :host { display: block; padding: 1rem; }
        section { margin-bottom: 1.5rem; }
        h3 { margin: 0 0 0.5rem; }
        .mock { color: var(--lumo-secondary-text-color); font-size: 0.9em; }
    `;

    render() {
        if (providers.length === 0) {
            return html`<p>No provider is configured under <code>quarkus.oidc-suite.providers</code>.</p>`;
        }
        return html`${providers.map(provider => this._provider(provider))}`;
    }

    _provider(provider) {
        return html`
            <section>
                <h3>${provider.id}</h3>
                <a href="${provider.loginUrl}" target="_blank">Sign in</a>
                ${provider.mocked ? html`
                    <p class="mock">Served by the fake identity provider. Pick one of its users on the login page:</p>
                    <ul>${provider.users.map(user => html`<li>${user.name} &lt;${user.email}&gt;</li>`)}</ul>`
                    : ''}
            </section>`;
    }
}

customElements.define('qwc-oidc-suite-providers', QwcOidcSuiteProviders);
