import Keycloak from 'keycloak-js';
import { API_BASE_URL } from '../utils/api_url';

const keycloakConfig = {
  url: API_BASE_URL,
  realm: 'vpms',
  clientId: 'vpms-web'
};

const keycloak = new Keycloak(keycloakConfig);

export default keycloak;